// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import kotlinx.coroutines.withContext
import com.publicshare.readlark.models.DownloadState
import com.publicshare.readlark.models.ModelSource
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.label
import com.publicshare.readlark.voice.Voice
import com.publicshare.readlark.voice.VoiceCatalog
import com.publicshare.readlark.voice.sizeMb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import kotlinx.coroutines.flow.MutableStateFlow
import com.publicshare.readlark.ui.screens.onboarding.FirstRunCard
import com.publicshare.readlark.ui.screens.onboarding.FirstRunRules
import com.publicshare.readlark.voice.DeviceGate
import com.publicshare.readlark.ui.screens.player.SleepTimerUi
import com.publicshare.readlark.playback.TimerMode
import com.publicshare.readlark.playback.TimerNow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import androidx.compose.ui.text.AnnotatedString
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.data.extract.DocStatus
import com.publicshare.readlark.data.extract.ExtractionStatus
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.publicshare.readlark.R
import com.publicshare.readlark.data.library.BookPrefsDao
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.PositionDao
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.ReaderModel
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.nowplaying.PlayerCommand
import com.publicshare.readlark.tts.api.Tier
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.ui.screens.player.SpeedSheetState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.nowplaying.PlayerSnapshot
import com.publicshare.readlark.playback.BookUnits
import com.publicshare.readlark.playback.LoadResult
import com.publicshare.readlark.playback.Move
import com.publicshare.readlark.playback.UserCommand
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.voice.VoiceCheck
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * RD1 on the real player (P4-08d). Opening the Reader loads the book paused at its saved sentence,
 * unless another book is playing (SY4); Play loads it then. Nothing here plays by itself (I5): only
 * [onPlayPause], a listener's tap. The page itself (highlight, text view) arrives with P4-10.
 */
/** What the Reader reads and who it tells (grouped, as the Library's deps are). */
@Suppress("LongParameterList") // the group exists to keep the ViewModel's own list short
class ReaderDeps @Inject constructor(
    val library: LibraryDao,
    val positions: PositionDao,
    val voices: VoiceCheck,
    val events: AppEvents,
    val settings: SettingsStore,
    val prefs: BookPrefsDao,
    val catalog: VoiceCatalog,
    val downloads: ModelSource,
)

/** The natural voice as F11 and the voice chip see it (P5-05). */
private data class NaturalNow(
    val installed: Boolean,
    val liveLimit: Float?,
    val downloading: FirstRunCard.Downloading?,
    val selected: VoiceKind,
)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the book's status follows the book
@HiltViewModel
@Suppress("TooManyFunctions") // ReaderModel's events, one function each, plus the card they act on
class ReaderViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val deps: ReaderDeps,
    private val player: PlayerConnection,
    @ApplicationContext private val context: Context,
    status: ExtractionStatus,
    private val gate: DeviceGate,
) : ViewModel(), ReaderModel {
    private val docSha = saved.toRoute<Route.Reader>().docSha

    private val doc = deps.library.observeLibrary()
        .map { rows -> rows.firstOrNull { it.document.docSha == docSha }?.document }
        .distinctUntilChanged()

    /** F01's status of this book: scan-only turns Play off with the E-IMP-04 banner (F07, F03). */
    private val docStatus = doc.flatMapLatest { d -> d?.let(status::of) ?: flowOf(null) }

    /** Played at least once since this Reader opened: the first-run hint goes (F11 step 4). */
    private val playedHere = MutableStateFlow(false)

    /** Kokoro installed, its live limit, its download in progress, and the voice in use when none is loaded. */
    private val natural = combine(deps.downloads.state, deps.downloads.model, deps.settings.settings) { d, m, s ->
        Triple(d, m, s.downloadsWifiOnly)
    }.mapLatest { (d, model, wifiOnly) ->
        val entry = deps.catalog.entry(Voice.KOKORO)
        val mine = model == Voice.KOKORO.model && entry != null
        val done = when (d) {
            is DownloadState.Waiting -> d.done
            is DownloadState.Downloading -> d.done
            is DownloadState.NeedsConfirmation -> d.done
            DownloadState.Verifying -> entry?.bytes
            else -> null
        }
        NaturalNow(
            installed = deps.catalog.installed(Voice.KOKORO),
            liveLimit = deps.catalog.liveLimit(Voice.KOKORO),
            downloading = if (mine && done != null) {
                FirstRunCard.Downloading((done / BYTES_PER_MB).toInt(), entry.sizeMb(), wifiOnly)
            } else {
                null
            },
            selected = deps.catalog.selected().kind,
        )
    }.flowOn(Dispatchers.IO)

    /** F11: the ready hint and the ON2 offer, from the settings and this Reader's own history. */
    private val firstRun = combine(
        deps.settings.settings,
        playedHere,
        natural,
        player.switchingTo,
    ) { s, played, n, sw ->
        voiceNow = n.selected
        switchingTo = sw?.let(Voice::ofId)
        FirstRunView(
            hint = s.listenedSecondsTotal == 0L && !played,
            offer = FirstRunRules.offerShows(
                s.listenedSecondsTotal,
                s.naturalVoiceOfferDismissed,
                gate.kokoroAllowed, // ON2 offers Kokoro, which needs the GPU (owner, 8 Dec 2026)
                naturalInstalled = n.installed,
            ),
            liveLimit = n.liveLimit,
            downloading = n.downloading.takeIf { gate.kokoroAllowed },
        )
    }

    /** The voice a book would read with now: the chip's name while nothing is loaded (F11 step 9). */
    @Volatile private var voiceNow: VoiceKind = VoiceKind.Phone

    /** A voice the listener just chose, still starting: the chip names it at once (owner, 9 Dec 2026). */
    @Volatile private var switchingTo: Voice? = null

    private fun voiceName(s: PlayerSnapshot?): String {
        val reading = s?.voice?.takeIf(String::isNotEmpty)?.let { Voice.ofEngine(it).kind }
        val kind = switchingTo?.kind ?: reading ?: voiceNow
        return context.getString(kind.label)
    }

    /** The snapshot of this book, and whether its Play was just pressed (shown as Preparing at once). */
    private val playerHere = combine(player.state, player.starting) { snapshot, starting ->
        snapshot?.takeIf { s -> s.docSha == docSha } to (starting == docSha)
    }

    override val state: StateFlow<ReaderUiState?> = combine(
        doc,
        deps.positions.observe(docSha),
        playerHere,
        docStatus,
        firstRun,
    ) { doc, position, (here, starting), status, first ->
        if (here != null && here.playState != PlayButtonState.Play) playedHere.value = true
        doc?.let {
            val ui = reader(it, here, position?.page ?: 0, status)
            // From the tap on, while the book and its voice load and before the player waits (owner, 12 Dec 2026)
            val shown = if (starting) ui.copy(player = ui.player.copy(playState = PlayButtonState.Preparing)) else ui
            withFirstRun(context, shown, first)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The speed just set on the slider, before its save lands: shown and used at once, so the slider
     * does not snap back mid-drag and "Use for all books" takes this one (audit UI-07).
     */
    private val pendingTenths = MutableStateFlow<Int?>(null)

    override val speed: StateFlow<SpeedSheetState?> = combine(
        deps.library.observeLibrary().map { rows -> rows.firstOrNull { it.document.docSha == docSha }?.document },
        deps.settings.settings.map { it.speedTenths },
        player.state,
        pendingTenths,
    ) { doc, default, snapshot, pending ->
        doc?.let {
            val here = snapshot?.takeIf { s -> s.docSha == docSha }
            val remainingS = here?.let { h -> (h.durationMs - h.positionMs).coerceAtLeast(0) / MS_PER_SECOND_D }
            speedSheetState(pending ?: it.speedTenths ?: default, snapshot?.rate, remainingS, voiceName(here))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var saveSpeed: Job? = null

    init {
        player.start()
        viewModelScope.launch { player.prepare(docSha) }
        // F11: the first book that opens ends first run (a shared PDF on a fresh install included).
        viewModelScope.launch { deps.settings.update { if (it.firstRunDone) it else it.copy(firstRunDone = true) } }
        viewModelScope.launch {
            // Play pressed before the first 20 pages showed the book is a scan: it waits for text that
            // never comes (extraction stops at 20 pages), so pause it once that is known (F03).
            docStatus.filter { it == DocStatus.ScanOnly }.first()
            if (player.state.value?.docSha == docSha) player.send(PlayerCommand.Pause)
        }
    }


    override fun onSpeed(speed: Float) {
        val tenths = (speed * TENTHS).roundToInt().coerceIn(Tiers.MIN_TENTHS, Tiers.MAX_TENTHS)
        if (player.state.value?.docSha == docSha) player.send(PlayerCommand.Speed(tenths / TENTHS))
        pendingTenths.value = tenths
        saveSpeed?.cancel()
        saveSpeed = viewModelScope.launch {
            delay(SAVE_AFTER_MS) // the slider sends many values; keep the last
            deps.prefs.setSpeed(docSha, tenths)
        }
    }

    override fun onCleared() {
        // Leaving within the save's wait must not lose the speed just set (audit UI-07).
        val unsaved = pendingTenths.value?.takeIf { saveSpeed?.isActive == true }
        if (unsaved != null) {
            CoroutineScope(Dispatchers.IO).launch { runCatching { deps.prefs.setSpeed(docSha, unsaved) } }
        }
        super.onCleared()
    }

    override fun onUseSpeedForAll() {
        val tenths = speed.value?.let { (it.speed * TENTHS).roundToInt() } ?: return
        viewModelScope.launch { deps.settings.update { it.copy(speedTenths = tenths) } }
    }

    private fun reader(
        doc: DocumentEntity,
        snapshot: PlayerSnapshot?,
        savedPage: Int,
        status: DocStatus?,
    ): ReaderUiState {
        val page = snapshot?.page ?: savedPage
        val chapter = BookUnits.partOf(page) + 1
        val scanOnly = if (ReaderScan.playable(status)) null else context.getString(R.string.scan_only_book)
        val card = card(chapter, BookUnits.lastPart(doc.pageCount) + 1, snapshot)
        return ReaderUiState(
            title = doc.title,
            location = context.getString(R.string.reader_location, chapter, page + 1),
            banner = scanOnly?.let(::AnnotatedString),
            bannerKind = BannerKind.Warning,
            player = card.copy(playDisabledReason = scanOnly),
        )
    }

    private fun card(chapter: Int, chapters: Int, s: PlayerSnapshot?): ReaderPlayer {
        val position = s?.positionMs ?: 0L
        val duration = s?.durationMs ?: 0L
        val speed = s?.speed ?: 1f
        val speedNumber = String.format(Locale.getDefault(), "%.1f", speed)
        return ReaderPlayer(
            position = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
            positionDescription = context.getString(
                R.string.reader_position_description,
                chapter,
                (position / MS_PER_MINUTE).toInt(),
                (duration / MS_PER_MINUTE).toInt(),
            ),
            elapsed = clock(position),
            chapter = context.getString(R.string.reader_chapter_of, chapter, chapters),
            remaining = MINUS + clock((duration - position).coerceAtLeast(0)),
            playState = s?.playState ?: PlayButtonState.Play,
            speed = context.getString(R.string.speed_value, speed),
            speedDescription = context.getString(R.string.speed_chip_description, speedNumber),
            voice = voiceName(s),
            timer = timerChip(context, s?.timer),
            timerDescription = timerDescription(context, s?.timer),
            status = s?.waitSeconds?.let { seconds -> waitStatus(context, s.cooling, seconds) },
        )
    }

    @UserCommand
    override fun onPlayPause() {
        if (state.value?.player?.playDisabledReason != null) return // scan-only (E-IMP-04): nothing to read
        val here = player.state.value?.takeIf { it.docSha == docSha }
        if (player.starting.value == docSha && here?.playState != PlayButtonState.Pause) {
            player.send(PlayerCommand.Pause) // a tap on Preparing while the book loads: stop the start
            return
        }
        when (here?.playState) {
            PlayButtonState.Replay -> askToRestart()
            null -> viewModelScope.launch {
                if (player.loadAndPlay(docSha) == LoadResult.NO_VOICE) deps.voices.noVoice() // E-TTS-03 on Play
            }
            else -> player.playPause()
        }
    }

    /** F03 Ended: "Start {title} again from the beginning?" Start again / Cancel. */
    private fun askToRestart() {
        val title = state.value?.title.orEmpty()
        deps.events.send(
            AppEvent.Dialog(
                title = R.string.restart_title,
                message = R.string.finished_banner_rest,
                confirm = R.string.action_start_again,
                dismiss = R.string.action_cancel,
                titleArgs = listOf(title),
            ) { player.send(PlayerCommand.Restart) },
        )
    }

    override fun onMove(move: Move) = player.send(PlayerCommand.Navigate(move))

    override fun onBack30() = player.send(PlayerCommand.Back30)

    override fun onForward30() = player.send(PlayerCommand.Forward30)

    override fun onSeek(fraction: Float) = player.send(PlayerCommand.SeekTo(fraction))

    /** F11 ON2 "Not now": the offer never shows again; Voices still offers the natural voice. */
    override fun onNotNow() {
        viewModelScope.launch { deps.settings.update { it.copy(naturalVoiceOfferDismissed = true) } }
    }

    /** F11 step 7: the download runs in the card while listening goes on; Wi-Fi only unless allowed (F09). */
    override fun onDownloadNatural() {
        // The downloader writes its job file and calls the system's downloader: off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            val entry = deps.catalog.entry(Voice.KOKORO) ?: return@launch
            deps.downloads.start(entry, allowMobileData = !deps.settings.current().downloadsWifiOnly)
        }
    }

    override fun onCancelDownload() {
        viewModelScope.launch(Dispatchers.IO) { deps.downloads.cancel() }
    }


    private companion object {
        const val MS_PER_MINUTE = 60_000L
        const val MS_PER_SECOND = 1_000L
        const val SECONDS_PER_MINUTE = 60
        const val MINUS = "−"
        const val TENTHS = 10f
        const val SAVE_AFTER_MS = 400L
        const val MS_PER_SECOND_D = 1_000.0
        const val BYTES_PER_MB = 1_000_000L

        /** "12:04": minutes and seconds of the chapter. */
        fun clock(ms: Long): String {
            val seconds = ms / MS_PER_SECOND
            return String.format(Locale.ROOT, "%d:%02d", seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
        }
    }
}

/**
 * PL3 for a speed (F04): tiers from the voice's measured [rate] for the phone's voice too (owner,
 * 5 Dec 2026; I8), and above the live limit the expected wait over [remainingS] of this chapter.
 */
internal fun speedSheetState(tenths: Int, rate: Double?, remainingS: Double?, voice: String): SpeedSheetState {
    val ahead = Tiers.tier(rate, tenths) == Tier.AHEAD
    val wait = if (ahead && rate != null && remainingS != null) Tiers.waitSeconds(remainingS, rate, tenths) else null
    return SpeedSheetState(
        speed = tenths / TENTHS_F,
        liveLimit = Tiers.liveLimitTenths(rate)?.let { it / TENTHS_F },
        voice = voice,
        waitSeconds = wait,
        maxSpeed = Tiers.maxOfferedTenths(rate) / TENTHS_F,
    )
}

private const val TENTHS_F = 10f

/** F08 chip: "29:41" or "End of ch."; null when off (the chip shows the moon alone). */
private fun timerChip(context: Context, timer: TimerNow?): String? = when (timer?.mode) {
    is TimerMode.Duration -> SleepTimerUi.chipTime(timer)
    is TimerMode.EndOfChapter -> context.getString(R.string.timer_chip_end_of_chapter)
    else -> null
}

/** F08: "Sleep timer, {n} minutes left" or "Sleep timer, end of chapter"; null when off. */
private fun timerDescription(context: Context, timer: TimerNow?): String? = when (timer?.mode) {
    is TimerMode.Duration -> SleepTimerUi.minutesLeft(timer).let {
        context.resources.getQuantityString(R.plurals.timer_chip_description, it, it)
    }
    is TimerMode.EndOfChapter -> context.getString(R.string.timer_chip_end_of_chapter_description)
    else -> null
}

/**
 * PL6's status while the player waits: "Cooling down…" when too hot (E-PLY-03), else the wait, rounded
 * up to 5 s below a minute and to whole minutes from a minute on (F04 "Expected wait").
 */
private fun waitStatus(context: Context, cooling: Boolean, seconds: Int): String = when {
    cooling -> context.getString(R.string.cooling_down) + " " + context.getString(R.string.error_ply_03)
    seconds >= WAIT_MINUTE_S -> ((seconds + WAIT_MINUTE_S - 1) / WAIT_MINUTE_S).let {
        context.resources.getQuantityString(R.plurals.preparing_status_minutes, it, it)
    }
    else -> ((seconds + WAIT_STEP_S - 1) / WAIT_STEP_S * WAIT_STEP_S).let {
        context.resources.getQuantityString(R.plurals.preparing_status, it, it)
    }
}

private const val WAIT_MINUTE_S = 60
private const val WAIT_STEP_S = 5

/** F11's state for one Reader: the ready hint, whether ON2 is offered, and the download in progress. */
private data class FirstRunView(
    val hint: Boolean,
    val offer: Boolean,
    val liveLimit: Float? = null,
    val downloading: FirstRunCard.Downloading? = null,
)

/** F11 step 4: "Tap play to start." in bold, then the hint. */
private fun readyHint(context: Context): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(context.getString(R.string.ready_status)) }
    append(' ')
    append(context.getString(R.string.ready_hint))
}

/** F11: the ready hint under the app bar (a scan-only book's banner comes first) and the ON2 card. */
private fun withFirstRun(context: Context, state: ReaderUiState, first: FirstRunView): ReaderUiState {
    val hinted = if (first.hint && state.banner == null) {
        state.copy(banner = readyHint(context), bannerKind = BannerKind.Info, bannerRaised = true)
    } else {
        state
    }
    val offer = FirstRunCard.Offer(FirstRunRules.NATURAL_VOICE_MB, liveLimit = first.liveLimit)
    return hinted.copy(firstRun = first.downloading ?: offer.takeIf { first.offer })
}
