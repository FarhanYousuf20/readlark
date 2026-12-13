// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.awaitCancellation
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.guard
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.dev.DevOverrides
import android.os.SystemClock
import android.content.Context
import com.publicshare.readlark.data.extract.ExtractionStatus
import com.publicshare.readlark.R
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.ui.theme.CoverArt
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.publicshare.readlark.data.extract.ExtractedPageStore
import com.publicshare.readlark.data.extract.ExtractionScheduler
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.PositionDao
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.importing.PasteSaver
import com.publicshare.readlark.text.DocumentText
import com.publicshare.readlark.text.ExtractionOrder
import com.publicshare.readlark.text.PageBudget
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.SpeechUnit
import com.publicshare.readlark.text.TextLine
import com.publicshare.readlark.text.TextPipeline
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.tts.api.DefaultVoice
import com.publicshare.readlark.tts.api.EngineChoice
import com.publicshare.readlark.tts.api.FellBack
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.ui.screens.paste.PASTE_LIMIT
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.Route
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The host's clocks: [wall] for "last opened" times, and the sleep timer's monotonic clock, which
 * the debug menu's clock offset moves (UF9; release builds bind no overrides, so it is
 * `elapsedRealtime` itself).
 */
class HostClocks @Inject constructor(val wall: Clock, private val overrides: DevOverrides) {
    fun timerMs(): Long = SystemClock.elapsedRealtime() + overrides.state.value.clockOffsetMillis
}

/**
 * What playback needs from the app (A2): the library row, the text of each 10-page part (§4.3),
 * the saved position (F03) and the voice (§11.1). Text never reaches a log from here.
 */
@Singleton
@Suppress("LongParameterList") // the sources a book's playback draws on, all injected
class AppPlaybackHost @Inject constructor(
    private val library: LibraryDao,
    private val positions: PositionDao,
    private val text: BookText,
    private val registry: EngineRegistry,
    private val settings: SettingsStore,
    @ApplicationContext private val context: Context,
    private val clocks: HostClocks,
    private val status: ExtractionStatus,
    device: DeviceConditionsSource,
    private val diagnostics: DiagnosticsLog,
    private val events: AppEvents,
    private val capabilities: CapabilityStore,
    private val index: SegmentIndex,
) : PlaybackHost {
    override val conditions: Flow<DeviceConditions> = device.conditions

    override val timerClock: () -> Long = clocks::timerMs

    override fun log(event: String, vararg props: Pair<String, Any?>) = diagnostics.log(event, *props)

    /** Settings' writes for listening time, off the main thread; DataStore keeps them in order. */
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO + diagnostics.guard("host_writes"))

    override fun listened(seconds: Long) {
        writes.launch { settings.update { it.copy(listenedSecondsTotal = it.listenedSecondsTotal + seconds) } }
    }

    // Every load asks for its book first, so the segment index is started (and a crash's leftovers
    // cleared, §8.2) before any audio is made: started later, by Settings or Storage opening mid-book,
    // its sweep deleted the audio being written and playback waited for ever (crash and ANR audit).
    // It also knows the audio already on disk from the first load on. Once only; safe to repeat.
    override suspend fun book(docSha: String): BookInfo? = index.start().let { library.get(docSha) }?.let {
        val speed = it.speedTenths ?: settings.current().speedTenths
        BookInfo(it.docSha, it.title, it.pageCount, speed, scanOnly = status.scanOnly(it))
    }

    override suspend fun part(docSha: String, part: Int, first: Boolean): List<SpeechUnit> =
        library.get(docSha)?.let { text.part(it, part, first) }.orEmpty()

    override suspend fun savedPlace(docSha: String): SavedPlace? =
        positions.get(docSha)?.let { SavedPlace(it.page, it.charOffset, it.pipelineVersion) }

    override suspend fun save(docSha: String, place: SavedPlace, progressPermille: Int) {
        if (library.get(docSha) == null) return // removed meanwhile (F02): no orphan position
        val row = ReadingPositionEntity(
            docSha, place.page, place.charOffset, place.pipelineVersion, progressPermille, clocks.wall.millis(),
        )
        positions.save(row)
    }

    /**
     * F05: the listener's voice, else the best one Live at 1.0x on this phone ([DefaultVoice]). Off the
     * main thread: starting a natural voice takes seconds (about 9 s for Kokoro on a budget phone), and
     * the playback service calls this from its main-thread scope (the ANR of 9 Dec 2026).
     */
    override suspend fun voice(): Synthesizer? {
        var made: EngineChoice? = null
        val choice = try {
            withContext(Dispatchers.Default) {
                val chosen = settings.current().defaultVoiceId
                val accept = DefaultVoice.accepting(chosen, registry.providers) { provider ->
                    provider.fingerprint?.let {
                        capabilities.rCool(provider.engineId.value, it, DefaultVoice.AT_TENTHS)
                    }
                }
                registry.best(accept).also { made = it }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // The caller gave up while the voice started: close it, or its model stays in memory (PB-13).
            (made as? EngineChoice.Ready)?.synthesizer?.close()
            throw e
        } as? EngineChoice.Ready ?: return null
        choice.fellBack?.let(::fellBack)
        return choice.synthesizer
    }

    private val told = java.util.concurrent.ConcurrentHashMap.newKeySet<FellBack>()

    /**
     * F05 "Engine fell back", once per session each: E-TTS-01 when a natural voice could not start,
     * E-TTS-02 when it crashed twice, with Details opening Diagnostics (F10).
     */
    private fun fellBack(why: FellBack) {
        if (!told.add(why)) return
        val crashed = why == FellBack.CRASHED
        events.send(
            AppEvent.Snackbar(
                R.string.error_tts_01,
                action = R.string.action_details.takeIf { crashed },
                code = if (crashed) "E-TTS-02" else "E-TTS-01",
                onAction = { events.send(AppEvent.Open(Route.Diagnostics)) },
            ),
        )
    }

    override suspend fun lastListened(): String? = positions.lastListened()

    override val hideTitle: Flow<Boolean> =
        settings.settings.map { it.hideTitleOnLockScreen }.distinctUntilChanged()

    override suspend fun cover(title: String): ByteArray =
        withContext(Dispatchers.Default) { CoverArt.png(context, title) }

    override val notificationIcon: Int = R.drawable.ic_launcher_monochrome
}

/** The speech units of a book's parts: a PDF from its extracted pages, a paste from its own file. */
class BookText @Inject constructor(
    private val pages: ExtractedPageStore,
    private val extraction: ExtractionScheduler,
    private val storage: AppStorage,
    private val diagnostics: DiagnosticsLog,
    private val status: ExtractionStatus,
) {
    private val pipeline = TextPipeline()

    suspend fun part(doc: DocumentEntity, part: Int, first: Boolean): List<SpeechUnit> = text(doc, part, first).units

    /** The part's units and its pages' statuses (the Reader's scan dividers, F07). */
    suspend fun text(doc: DocumentEntity, part: Int, first: Boolean = false): DocumentText =
        if (doc.sourceType == SourceType.PASTE) paste(doc.docSha) else pdf(doc, part, first)

    /** Waits until the part's pages and the pages around them are extracted (F01 keeps going meanwhile). */
    private suspend fun pdf(doc: DocumentEntity, part: Int, first: Boolean): DocumentText {
        val firstPage = part * BookUnits.PART_PAGES
        val partPages = firstPage..minOf(doc.pageCount - 1, firstPage + BookUnits.PART_PAGES - 1)
        val needed = ExtractionOrder.segmentationPages(partPages, doc.pageCount).toSet()
        // F03: the text playback needs is extracted first; a running job is re-ordered only if it lacks it.
        val missing = !pages.extracted(doc.docSha).containsAll(needed)
        if (missing) extraction.enqueue(doc.docSha, firstPage, reorder = first)
        // A deferred extraction (the system holding background work back) must not leave the load waiting
        // silently for ever: each minute without the pages it is logged and asked for again, and the
        // listener still sees "Preparing" (crash and ANR audit, 9 Dec 2026).
        var waited = 0
        while (withTimeoutOrNull(EXTRACTION_WAIT_MS) {
                pages.observeExtractedCount(doc.docSha).first { pages.extracted(doc.docSha).containsAll(needed) }
            } == null
        ) {
            // A scan-only book's extraction stopped on purpose (E-IMP-04): its pages are not coming, so it
            // waits quietly rather than asking again each minute. It never ends the book early (I1).
            if (status.scanOnly(doc)) awaitCancellation()
            waited++
            diagnostics.log("extraction_waiting", "minutes" to waited)
            extraction.enqueue(doc.docSha, firstPage, reorder = true)
        }
        return withContext(Dispatchers.Default) { pages.text(doc.docSha, doc.pageCount, partPages, pipeline) }
    }

    /** A paste is one page of up to [PASTE_LIMIT] characters (P4-04). */
    private suspend fun paste(docSha: String): DocumentText = withContext(Dispatchers.IO) {
        val file = File(storage.libraryDir, docSha + PasteSaver.EXTENSION)
        val lines = if (file.isFile) file.readText(Charsets.UTF_8).split('\n') else emptyList()
        val textLines = lines.mapIndexed { i, line ->
            TextLine(line, PdfRect(MARGIN, i * LINE, PASTE_WIDTH - MARGIN, (i + 1) * LINE))
        }
        val page = PageText(0, PASTE_WIDTH, lines.size * LINE, textLines)
        TextPipeline(budget = PageBudget(maxChars = PASTE_LIMIT, maxNanos = PASTE_NANOS)).process(listOf(page), 1)
    }

    private companion object {
        const val EXTRACTION_WAIT_MS = 60_000L // then logged and asked for again
        const val PASTE_WIDTH = 612f
        const val MARGIN = 72f
        const val LINE = 14f
        const val PASTE_NANOS = 30_000_000_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PlaybackHostModule {
    @Binds
    abstract fun playbackHost(impl: AppPlaybackHost): PlaybackHost
}
