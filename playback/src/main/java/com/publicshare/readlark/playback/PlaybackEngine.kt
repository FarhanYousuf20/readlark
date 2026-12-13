// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.text.SpeechUnit
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.delay
import com.publicshare.readlark.segments.SpaceResult
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.tts.api.RenderBands
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How a load ended. */
/** How a load ended; SUPERSEDED when a newer load replaced it before it finished. */
/** [NO_TEXT]: a scan-only book (E-IMP-04), never loaded: its Play is disabled and the session stays as it was. */
enum class LoadResult { LOADED, MISSING, NO_TEXT, NO_VOICE, SUPERSEDED }

/** Something the listener must be told (the service passes it to the app's screens). */
/** E-TTS-04 (skipped), E-STO-01 (cache evicted to keep playing), E-STO-02 (no room: paused at a sentence end). */
enum class PlaybackEvent { SENTENCE_SKIPPED, STORAGE_EVICTED, STORAGE_FULL }

/**
 * The loaded book and the unit being read: what the screens follow (session extras).
 * [minutesLeft] is the rest of this chapter plus the chapters after it at this chapter's length
 * (PL1 "2 h 10 min left"); it firms up as audio is made.
 */
data class NowReading(
    val docSha: String,
    val unit: Int,
    val page: Int,
    val minutesLeft: Int,
    /** Where the sentence starts in the page's text (with [page], the sentence's place, F07). */
    val charStart: Int = 0,
    /** The voice's measured R_cool for the speed tiers (§11.3, I8); null until measured. */
    val rCool: Double? = null,
    /** The engine reading it ([com.publicshare.readlark.tts.api.EngineId]): the voice chip, F11 step 9. */
    val voice: String = "",
)

/** What the media session shows of the loaded book (§9). */
class BookSession(val info: BookInfo, val timeline: ChapterTimeline)

/**
 * One book in the player at a time (ARCHITECTURE §7, §9, F03): loads it part by part, resumes at
 * the saved sentence, runs the scheduler and the waiting playlist, and saves the position on every
 * sentence and on pause. It never starts playback (I5): every method here prepares, seeks or stops;
 * play comes only from a user's command through the media session. Main thread only.
 */
@Suppress(
    "TooManyFunctions", // the engine's commands (load, seek, navigate, speed, step down) and their helpers
    "LongParameterList", // the player, store, host, capabilities and scope, plus the touch yield and a clock
)
class PlaybackEngine(
    private val player: Player,
    private val store: SegmentStore,
    private val host: PlaybackHost,
    private val capabilities: CapabilityStore,
    private val scope: CoroutineScope,
    private val touch: TouchYield = TouchYield.NONE,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) : Player.Listener {
    @Suppress("LongParameterList") // the parts of one loaded book, held together
    private class Book(
        val info: BookInfo,
        val units: BookUnits,
        val scheduler: Scheduler,
        val playlist: WaitingPlaylist,
        val scope: CoroutineScope,
        val timeline: ChapterTimeline,
        voice: Synthesizer,
    ) {
        /** The voice units are made with; the next rung's after a step-down (§11.5). Main thread. */
        @Volatile var voice: Synthesizer = voice

        /** The voice's measured R_cool (§11.3); null until measured. */
        var rCool: Double? = null
    }

    private var book: Book? = null
    private var generation = 0

    /**
     * One voice change at a time (a listener's switch, a step-down after crashes): two at once started
     * two engines and could close the same one twice (crash and ANR audit, 9 Dec 2026).
     */
    private val voiceLock = Mutex()
    private var loading: Deferred<LoadResult>? = null
    private var toldSkipped = false
    private var toldEvicted = false
    private var lastSpeed = 1f

    /** F10: listening time, counted only while audio plays. */
    private val listening = ListeningClock(clock)

    /** Hands the seconds heard so far to the app (each minute and whenever playback stops). */
    private val reportListening: () -> Unit = { listening.take().takeIf { it > 0 }?.let(host::listened) }

    /** Audio playing or not, for [listening]. */
    private val listeningWatch = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            listening.playing(isPlaying)
            if (!isPlaying) reportListening()
        }
    }

    /** §8.4 (I3): the playing book's next 90 s and last 60 s stay pinned. */
    private val pins = BookPins(store)

    /** F09 E-STO-02: pause at the next sentence end. */
    private val spaceStop = BoundaryStop(player, scope) { unit -> seekToUnit(unit) }
    private val saver = PositionSaver(host, scope)

    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = EVENT_BUFFER)
    val events: SharedFlow<PlaybackEvent> = _events

    private val _now = MutableStateFlow<NowReading?>(null)
    val now: StateFlow<NowReading?> = _now

    /** The loaded book for the media session; null when none is. */
    val session: BookSession? get() = book?.let { BookSession(it.info, it.timeline) }

    /** Called when the timeline changes (a unit, a seek, a part loaded): the session redraws. */
    var onTimelineChanged: () -> Unit = {}

    /** F04: stalls, PL6's wait, and speed changes reaching the scheduler. */
    val watch = PlayerWatch(
        player,
        scope,
        clock,
        expectedWaitMs = {
            book?.let { b ->
                // A pre-roll wait is the whole stretch still to make, not one sentence.
                val s = b.scheduler
                preRoll.waitS(s.aheadSeconds(), rateOf(b), s.consumption, s.leftS())
                    ?.let { return@let (it * MS_PER_S).toLong() }
                val unit = b.playlist.current.takeIf { it < b.units.size } ?: return@let null
                val audioMs = b.units[unit].estPhonemes * LengthEstimator.US_PER_PHONEME / US_PER_MS
                (audioMs / b.scheduler.rEwma.value).toLong()
            }
        },
        onSpeed = { speed ->
            if (speed != lastSpeed) host.log("speed_change", "from" to lastSpeed, "to" to speed)
            lastSpeed = speed
            book?.scheduler?.consumption = speed.toDouble() / UnitRenderer.BAND
        },
        onWaitEnded = { ms, first -> logWait(ms, first) },
    )

    /** F08: the sleep timer, run on this player; it only ever pauses (I5). */
    val sleep = SleepTimerDriver(player, scope, host.timerClock, { unit -> seekToUnit(unit) }) { mode, fired ->
        val set = when (mode) {
            is TimerMode.Duration -> mode.minutes.toString()
            else -> "end_of_chapter"
        }
        host.log("sleep_timer", "set" to set, "ended_by" to if (fired) "timer" else "user")
    }

    /** §12: heat and power, applied to the scheduler; [HeatWatch.cooling] is E-PLY-03. */
    val heat = HeatWatch(
        scope,
        host.conditions,
        clock,
        rates = { book?.let { b -> b.scheduler.rEwma.value to b.rCool } },
        apply = { mode, conditions ->
            book?.scheduler?.synthesis = mode
            host.log("thermal", "heat" to conditions.heat, "synthesis" to mode)
        },
    )

    /** The chapter (10-page part, §4.3) of the sentence being read; null with no book. */
    val chapter: Int? get() = book?.let { b -> chapterOf(b.units, b.playlist.current) }

    init {
        player.addListener(this)
        player.addListener(sleep)
        player.addListener(listeningWatch)
    }



    /** For the data source, from loader threads (§12 EMERGENCY holds ready audio, as does the pre-roll). */
    fun resolve(uri: Uri): Resolved {
        val b = book.takeUnless { heat.holdsReady }
        val what = b?.playlist?.resolve(uri)
        return if (b == null || what == null || preRolling(b, what)) Resolved.Wait else what
    }

    /**
     * A voice slower than real time waits once for a stretch with no gap ([PreRoll], owner 9 Dec 2026),
     * instead of after every sentence. While paused, a wait starts whatever is made, so Play goes on with the
     * same wait rather than playing one sentence and then waiting.
     */
    private fun preRolling(b: Book, what: Resolved): Boolean {
        if (what == Resolved.Silence) return false
        val s = b.scheduler
        val made = (what as? Resolved.Segment)?.let { store.state(it.key) is SegmentState.Ready } == true
        val was = preRoll.holding
        val ahead = s.aheadSeconds()
        val rate = rateOf(b)
        val holds = preRoll.holds(made, ahead, preRoll.target(rate, s.consumption, s.leftS()), s.idle, playing)
        if (holds != was) {
            host.log(if (holds) "preroll_start" else "preroll_end", "ahead_s" to ahead.toInt(), "r" to rate)
        }
        return holds
    }

    /** R for [b]: measured while reading once enough units are made, else the voice's stored R_cool. */
    private fun rateOf(b: Book): Double {
        val measured = b.scheduler.rEwma.value
        return if (b.scheduler.measuredUnits >= MEASURED_ENOUGH) measured else b.rCool ?: measured
    }

    private val preRoll = PreRoll()

    /** The listener's Play, mirrored for the loader threads ([preRolling]). */
    @Volatile private var playing = false

    /** [playing] as a flow: the pin timer runs only while the listener plays (audit PB-19). */
    private val playingNow = MutableStateFlow(false)

    fun requestAgain() {
        book?.scheduler?.requestAgain()
    }

    /**
     * Loads [docSha] at [at], or at its saved place, prepared and paused (I5). Loading the book that
     * is already loaded, with no place given, changes nothing.
     */
    suspend fun load(docSha: String, at: SavedPlace? = null): LoadResult {
        val same = book?.takeIf { it.info.docSha == docSha }
        // F07 tap to read: a place in the loaded parts is a seek, not a reload.
        val seekTo = same?.units?.takeIf { at != null && BookUnits.partOf(at.page) in it.startPart..it.loadedThrough }
            ?.let { Resume.unitFor(it, at) }
        if (seekTo != null) seekToUnit(seekTo)
        if (same != null && (at == null || seekTo != null)) return LoadResult.LOADED
        // The latest load wins: one still waiting (for text, say) is cancelled, never raced.
        loading?.cancel()
        val attempt = scope.async { start(docSha, at) }
        loading = attempt
        return try {
            attempt.await()
        } catch (e: CancellationException) {
            if (!currentCoroutineContext().isActive) throw e
            LoadResult.SUPERSEDED
        }
    }

    private suspend fun start(docSha: String, at: SavedPlace?): LoadResult {
        val info = host.book(docSha)
        val voice = info?.takeUnless { it.scanOnly }?.let { host.voice() }
        return when {
            info == null -> LoadResult.MISSING
            info.scanOnly -> LoadResult.NO_TEXT
            voice == null -> LoadResult.NO_VOICE
            else -> LoadResult.LOADED.also { open(info, voice, at) }
        }
    }

    private suspend fun open(info: BookInfo, voice: Synthesizer, at: SavedPlace?) {
        val docSha = info.docSha
        unload()
        // Every suspension comes before the book's scope exists, so a newer load cannot cancel this one halfway
        // and leave its scheduler running unseen (two schedulers wrote one temp file: SY4 on API 36).
        val prepared = prepare(info, voice, at)
        val units = prepared.units
        units.append(units.startPart, PlayUnits.of(docSha, prepared.first, voice))
        var self: Book? = null
        val bookScope = bookScope { self }
        val retired = { bookScope.launch(Dispatchers.Main) { self?.let { stepDown(it) } }; Unit }
        val scheduler = Scheduler(docSha, units, store, voice, bookScope, retired, touch, clock).also {
            it.synthesis = heat.synthesis // §12: the phone's state, before the first unit
            it.start()
        }
        val playlist = WaitingPlaylist(player, units, scheduler, ++generation, unitChanged)
        val realUs = { i: Int -> (store.state(units[i].key) as? SegmentState.Ready)?.durationUs }
        val timeline = ChapterTimeline(units, realUs, clock)
        val loaded = Book(info, units, scheduler, playlist, bookScope, timeline, voice)
            .also { it.rCool = prepared.rCool }
        self = loaded
        // F04: the book's own speed, applied at once (no play: I5). v1 renders at band 1.0 (§6.1).
        val band = RenderBands.bandFor(info.speedTenths)
        player.playbackParameters = PlaybackParameters(RenderBands.playerSpeed(info.speedTenths, band))
        scheduler.consumption = info.speedTenths.toDouble() / band
        bookScope.coroutineContext.job.invokeOnCompletion { loaded.voice.close() } // after any synthesis has stopped
        book = loaded
        playlist.load(Resume.unitFor(units, prepared.place))
        bookScope.launch {
            feedParts(host, info, { loaded.voice }, units) { part, added, keyedFor ->
                if (book === loaded) {
                    // Keyed while the voice stepped down (§11.5): keyed again for the one now in use.
                    val now = loaded.voice
                    val keyed = if (keyedFor === now) added else added.map { PlayUnits.rekeyed(docSha, it, now) }
                    units.append(part, keyed)
                    playlist.partsAdded()
                    onTimelineChanged()
                }
            }
        }
        val tag = docSha.take(DOC_TAG) // F10: a document only as its first 8 hex characters
        host.log("book_loaded", "doc" to tag, "voice" to voice.engineId.value, "pages" to info.pageCount)
        bookScope.launch { logEachMinute(scheduler) }
        bookScope.launch {
            // Paused, nothing moves and nothing wakes the phone; Play repins at once (audit PB-19).
            launch {
                while (true) {
                    playingNow.first { it }
                    withContext(Dispatchers.Main) { repin() }
                    delay(REPIN_EVERY_MS)
                }
            }
            scheduler.space.collect { result -> withContext(Dispatchers.Main) { onSpace(result) } }
        }
        bookScope.launch {
            scheduler.gaveUp.filterNotNull().collect {
                if (!toldSkipped) _events.tryEmit(PlaybackEvent.SENTENCE_SKIPPED) // E-TTS-04: once per session
                toldSkipped = true
            }
        }
    }

    /**
     * The voice crashed twice in a row (§11.4): on to the next rung (§11.5). Units queued in the
     * player whose audio is already made keep it and play on (F05-AT07); every other unit is keyed
     * for the new voice, so no segment is ever made by one voice under another's key (§8.3). The
     * host tells the listener (E-TTS-02) when the voice they hear changes.
     */
    private suspend fun stepDown(b: Book) = voiceLock.withLock {
        val next = host.voice() ?: return@withLock
        if (book !== b) return@withLock next.close()
        closingOnFailure(b, next) { stepDownTo(b, next) }
    }

    private suspend fun stepDownTo(b: Book, next: Synthesizer) {
        val old = b.voice
        val docSha = b.info.docSha
        // The new keys are worked out off the main thread; under the lock the re-key only picks.
        val ahead = withContext(Dispatchers.Default) { PlayUnits.rekeyedAll(docSha, b.units.snapshot(), next) }
        val playing = b.playlist.queuedUnits().filter { store.state(b.units[it].key) is SegmentState.Ready }.toSet()
        b.scheduler.switchVoice(next) {
            b.units.rekey { i, unit ->
                if (i in playing) unit else ahead.getOrNull(i) ?: PlayUnits.rekeyed(docSha, unit, next)
            }
            true
        }
        b.voice = next
        b.playlist.rekeyed()
        b.rCool = capabilities.rCool(next.engineId.value, next.modelFingerprint, PlayUnits.V1_BAND_TENTHS)
        voiceShown(b)
        host.log("voice_stepped_down", "from" to old.engineId.value, "to" to next.engineId.value)
        old.close()
        onTimelineChanged()
    }

    /**
     * The listener chose another voice (F05 VO1 and VO3, F11 Switch): [PlaybackHost.voice] now names
     * it. It takes over at the next sentence boundary whose audio in the new voice is ready, so the
     * change makes no gap (I7); until then the old voice reads on. In the current sentence's last
     * moments the player is already reading the next one, so it takes the boundary after, if the
     * sentence between is made in the old voice. A voice too slow to get ahead after [SWITCH_TRIES]
     * tries takes over at the next boundary anyway, and the player waits there.
     */
    suspend fun switchVoice() = voiceLock.withLock {
        // Each outcome is logged (engine ids and indexes only): a switch that gave up silently left the
        // listener's choice unheard with nothing to say why (owner, 9 Dec 2026).
        val b = book ?: return@withLock host.log("voice_switch", "result" to "no_book")
        val next = host.voice() ?: return@withLock host.log("voice_switch", "result" to "no_voice")
        val same = next.engineId == b.voice.engineId && next.modelFingerprint == b.voice.modelFingerprint
        closingOnFailure(b, next) {
            when {
                same -> next.close().also {
                    host.log("voice_switch", "result" to "same", "voice" to next.engineId.value)
                }
                !takeOver(b, next) -> next.close().also {
                    host.log(
                        "voice_switch", "result" to "gave_up", "to" to next.engineId.value,
                        "book_kept" to (book === b), "at" to b.playlist.current, "units" to b.units.size,
                    )
                }
                else -> Unit // handOver logs voice_switched
            }
        }
    }

    /**
     * Runs [change] with [next] started; if it fails or is cancelled before [next] reads [b], [next] is
     * closed, so no engine is left behind (crash and ANR audit, 9 Dec 2026).
     */
    @Suppress("TooGenericExceptionCaught") // rethrown once the voice is closed
    private suspend fun closingOnFailure(b: Book, next: Synthesizer, change: suspend () -> Unit) {
        try {
            change()
        } catch (e: Throwable) {
            if (b.voice !== next) next.close()
            throw e
        }
    }

    /** Gets [next] a sentence ahead of the player, then hands over; true once [next] reads [b]. */
    private suspend fun takeOver(b: Book, next: Synthesizer): Boolean {
        val keyed = withContext(Dispatchers.Default) { PlayUnits.rekeyedAll(b.info.docSha, b.units.snapshot(), next) }
        val ahead = UnitRenderer(b.info.docSha, store, next, clock) {}
        var done = false
        var tries = 0
        while (!done && book === b && tries++ < SWITCH_TRIES) {
            val from = b.playlist.current + if (b.playlist.nearEnd()) 2 else 1
            if (from < b.units.size) {
                val unit = PlayUnits.rekeyed(b.info.docSha, b.units[from], next)
                if (store.state(unit.key) !is SegmentState.Ready) {
                    withContext(Dispatchers.Default) { ahead.render(unit) }
                }
            }
            done = handOver(b, next, from, keyed)
        }
        return done || handOver(b, next, b.playlist.current + 1, keyed, anyway = true)
    }

    /**
     * From unit [from] on, [next] reads [b]. False if the player already passed [from], is reading
     * into it, or a sentence before it is not made in the old voice; [anyway] skips the last two.
     * Main thread.
     */
    private suspend fun handOver(
        b: Book,
        next: Synthesizer,
        from: Int,
        keyed: List<PlayUnit>,
        anyway: Boolean = false,
    ): Boolean {
        val docSha = b.info.docSha
        val switched = book === b && b.scheduler.switchVoice(next) {
            // Under the scheduler's lock and on the player's thread: the player cannot move meanwhile.
            val at = b.playlist.current
            (book === b && at < from && (anyway || clearOf(b, from))).also { ok ->
                // From the current sentence on, one not made yet is the new voice's too: the scheduler
                // now renders with it, and a segment is only ever made by the voice in its key.
                if (ok) {
                    b.units.rekey { i, unit ->
                        val keep = i < from && (i < at || store.state(unit.key) is SegmentState.Ready)
                        if (keep) unit else keyed.getOrNull(i) ?: PlayUnits.rekeyed(docSha, unit, next)
                    }
                }
            }
        }
        if (switched) {
            b.playlist.rekeyed() // no suspension since the re-key: the player is still before [from]
            val old = b.voice
            b.voice = next
            b.rCool = capabilities.rCool(next.engineId.value, next.modelFingerprint, PlayUnits.V1_BAND_TENTHS)
            voiceShown(b)
            host.log("voice_switched", "from" to old.engineId.value, "to" to next.engineId.value)
            old.close()
            onTimelineChanged()
        }
        return switched
    }

    /** [from] is not the item the player reads next, and every sentence before it is made (old voice). */
    private fun clearOf(b: Book, from: Int): Boolean {
        val at = b.playlist.current
        val reading = from == at + 1 && b.playlist.nearEnd()
        return !reading && (at + 1 until from).all { store.state(b.units[it].key) is SegmentState.Ready }
    }

    /** A unit of the loaded book (in-app sentence tap, F07). */
    suspend fun seekToUnit(index: Int) {
        val b = book ?: return
        b.playlist.seekTo(index.coerceIn(0, b.units.size))
    }

    /** F03 in-app previous/next sentence (tap) and paragraph (long-press), U16. */
    suspend fun navigate(move: Move) {
        val b = book ?: return
        when (val target = Navigation.target(move, b.units, b.playlist.current, player.currentPosition)) {
            null -> Unit
            Navigation.BEFORE_LOADED -> {
                // Before the first loaded part: reload from the end of the part before (§4.3).
                val lastPage = b.units.startPart * BookUnits.PART_PAGES - 1
                load(b.info.docSha, SavedPlace(lastPage, Int.MAX_VALUE, PIPELINE_VERSION))
            }
            else -> seekToUnit(target)
        }
    }

    /** §16: R, the buffer ahead, the speed and the heat, once a minute while playing. */
    private val logEachMinute: suspend (Scheduler) -> Unit = { scheduler ->
        while (true) {
            delay(LOG_EVERY_MS)
            withContext(Dispatchers.Main) {
                reportListening()
                if (player.playWhenReady) {
                    host.log(
                        "minute", "r" to scheduler.rEwma.value, "buffer_s" to scheduler.aheadSeconds(),
                        "speed" to lastSpeed, "thermal" to heatNow(),
                    )
                }
            }
        }
    }

    /** The phone's heat as the ladder uses it (§12), for the log. */
    private val heatNow: () -> Heat = { heat.effective.heat }

    /**
     * F10 §16: a wait for audio ended. After a load or a seek it is the time to first audio; any other
     * is a stall, with what explains it: the voice, speed, R, the buffer ahead and the phone's heat.
     */
    private val logWait: (Long, Boolean) -> Unit = { ms, first ->
        val b = book
        val voice = b?.voice?.engineId?.value
        if (first) {
            host.log("first_audio", "ms" to ms, "voice" to voice, "band" to UnitRenderer.BAND)
        } else {
            host.log(
                "playback_stall", "duration_ms" to ms, "voice" to voice, "speed" to lastSpeed,
                "r" to b?.scheduler?.rEwma?.value, "buffer_s" to b?.scheduler?.aheadSeconds(), "thermal" to heatNow(),
            )
        }
    }

    /** Moves the pins with the playhead; new segments become ready ahead, so this also runs on a timer. */
    private val repin: () -> Unit = {
        book?.let { b ->
            val (ahead, behind) = PinWindow.of(b.playlist.current, b.units.size) { i ->
                (store.state(b.units[i].key) as? SegmentState.Ready)?.durationUs
            }
            pins.hold(ahead.map { b.units[it].key }, behind.map { b.units[it].key })
        }
    }

    /** F09's free-space rule as playback sees it: E-STO-01 once per session; E-STO-02 pauses at a sentence end. */
    private val onSpace: (SpaceResult) -> Unit = { result ->
        when (result) {
            is SpaceResult.Evicted -> if (!toldEvicted) {
                host.log("cache_evict", "freed_mb" to result.bytes / BYTES_PER_MB, "reason" to "low_space")
                toldEvicted = true
                _events.tryEmit(PlaybackEvent.STORAGE_EVICTED)
            }
            SpaceResult.Full -> {
                spaceStop.arm()
                _events.tryEmit(PlaybackEvent.STORAGE_FULL)
            }
            SpaceResult.Ok -> Unit
        }
    }

    /** Keeps the measured rate for the speed tiers (A3 EngineCapability), on a background thread. */
    private val saveRate: (Book) -> Unit = { b ->
        val r = b.rCool
        if (r != null && b.scheduler.measuredUnits >= MEASURED_ENOUGH) {
            scope.launch(Dispatchers.IO + NonCancellable) { // the service may be ending (PB-17)
                capabilities.save(b.voice.engineId.value, b.voice.modelFingerprint, PlayUnits.V1_BAND_TENTHS, r)
            }
        }
    }

    /**
     * A book's own scope, on Default under the engine's. Its work that throws (parts, the scheduler, a
     * step-down) is logged and the book unloaded cleanly, so the listener can start again, instead of
     * the process dying (crash and ANR audit, 9 Dec 2026).
     */
    private fun bookScope(self: () -> Book?): CoroutineScope {
        val logged = ErrorGuard.handler("book") { event, area, error ->
            host.log(event, "area" to area, "error" to error)
        }
        val failed = CoroutineExceptionHandler { context, error ->
            logged.handleException(context, error)
            scope.launch { if (self() != null && book === self()) unload() }
        }
        return CoroutineScope(SupervisorJob(scope.coroutineContext.job) + Dispatchers.Default + failed)
    }

    /** What a book needs before its scope exists: its parts, its saved place, the voice's rate. */
    private data class Prepared(
        val units: BookUnits,
        val first: List<SpeechUnit>,
        val rCool: Double?,
        val place: SavedPlace?,
    )

    @Suppress("TooGenericExceptionCaught") // rethrown once the voice is closed
    private suspend fun prepare(info: BookInfo, voice: Synthesizer, at: SavedPlace?): Prepared = try {
        val place = at ?: host.savedPlace(info.docSha)
        val units = BookUnits(BookUnits.partOf(place?.page ?: 0), BookUnits.lastPart(info.pageCount))
        val first = host.part(info.docSha, units.startPart, first = true)
        val rCool = capabilities.rCool(voice.engineId.value, voice.modelFingerprint, PlayUnits.V1_BAND_TENTHS)
        Prepared(units, first, rCool, place)
    } catch (e: Throwable) {
        voice.close() // never handed on: a natural voice holds ~300 MB (killed at 862 MB, 9 Dec 2026)
        throw e
    }

    /** Stops and forgets the book; its position is saved first (F02 removal, a new book). */
    fun unload() {
        preRoll.reset()
        sleep.off() // F08: a new book (or none) clears the timer
        spaceStop.disarm()
        pins.release()
        val b = book ?: return
        saver.save(b.info, b.units, b.playlist.current)
        saveRate(b)
        book = null
        b.playlist.release()
        b.scope.cancel()
        player.stop()
        player.clearMediaItems()
        _now.value = null
    }

    /**
     * The screens learn a new voice at once, not at the next sentence: while paused that never came, so
     * the voice chip kept naming the old voice after a switch (owner, 9 Dec 2026).
     */
    private fun voiceShown(b: Book) {
        if (book === b) _now.update { it?.copy(voice = b.voice.engineId.value, rCool = b.rCool) }
    }

    /** The playlist moved to [unit]: the screens follow it, and the place is saved (F03). */
    private val unitChanged: (Int, Boolean) -> Unit = { unit, bySeek ->
        val b = book
        b?.timeline?.moveTo(unit, bySeek)
        if (b != null) {
            val chapter = chapterOf(b.units, unit)
            if (bySeek) chapter?.let(sleep::seeked) else sleep.advanced(unit, chapter)
            if (!bySeek) spaceStop.advanced(unit)
            repin()
        }
        if (b != null && unit < b.units.size) {
            val t = b.timeline
            val chapterLeftUs = t.durationUs() - t.positionUs(0)
            val laterUs = (t.chapterDurationUs(t.chapter) ?: 0L) * (t.chapterCount - 1 - t.chapter)
            val minutes = ((chapterLeftUs + laterUs) / US_PER_MINUTE).toInt()
            if (b.scheduler.measuredUnits >= MEASURED_ENOUGH) {
                b.rCool = b.scheduler.rEwma.value
                if (unit % SAVE_RATE_EVERY == 0) saveRate(b)
            }
            val at = b.units[unit]
            val voice = b.voice.engineId.value
            _now.value = NowReading(b.info.docSha, unit, at.page, minutes, at.charStart, b.rCool, voice)
            saver.save(b.info, b.units, unit)
        }
        onTimelineChanged()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        playing = playWhenReady
        playingNow.value = playWhenReady
        val b = book
        if (!playWhenReady && b != null) saver.save(b.info, b.units, b.playlist.current) // F03: on pause
        // A pause ends any E-STO-02 stop: it has happened (audit PB-21). If space is still short when
        // Play tries again, the scheduler reports Full and the stop is armed afresh.
        if (!playWhenReady) spaceStop.disarm()
        // Play again after E-STO-02: the listener may have freed space, so try writing again.
        if (playWhenReady && b?.scheduler?.space?.value == SpaceResult.Full) b.scheduler.retrySpace()
    }

    fun release() {
        unload()
        watch.release()
        player.removeListener(sleep)
        player.removeListener(listeningWatch)
        player.removeListener(this)
        saver.close()
    }

    companion object {
        private const val EVENT_BUFFER = 4

        /** [A, new] Sentences a chosen voice may try to get ahead of the player before it takes over anyway. */
        const val SWITCH_TRIES = 3

        /** [A, new] Units measured before R counts as this voice's rate (§11.3). */
        const val MEASURED_ENOUGH = 3
        const val MS_PER_S = 1000.0

        /** [A, new] Save the measured rate every this many units. */
        const val SAVE_RATE_EVERY = 10
        private const val US_PER_MS = 1_000.0
        private const val US_PER_MINUTE = 60_000_000L
        private const val BYTES_PER_MB = 1_048_576L
        private const val DOC_TAG = 8

        /** F10 §16: R, buffer and heat are logged once a minute while playing. */
        private const val LOG_EVERY_MS = 60_000L

        /** [A] How often the pins catch up with segments that became ready. */
        private const val REPIN_EVERY_MS = 2_000L
    }
}

/** Loads the parts after the first, in order, as their text is extracted (§4.3); [add] runs on Main. */
private suspend fun feedParts(
    host: PlaybackHost,
    info: BookInfo,
    voice: () -> Synthesizer,
    units: BookUnits,
    add: (part: Int, units: List<PlayUnit>, keyedFor: Synthesizer) -> Unit,
) {
    var part = units.nextPart
    while (part <= units.lastPart) {
        val text = host.part(info.docSha, part)
        val keyedFor = voice()
        val next = PlayUnits.of(info.docSha, text, keyedFor)
        withContext(Dispatchers.Main) { add(part, next, keyedFor) }
        part++
    }
}

/**
 * The chapter of [unit] (its 10-page part, §4.3); past the loaded units, the part still to load
 * (the next sentence is in it), and null only past the end of a fully loaded book.
 */
private fun chapterOf(units: BookUnits, unit: Int): Int? = when {
    unit < units.size -> BookUnits.partOf(units[unit].page)
    units.complete -> null
    else -> units.nextPart
}
