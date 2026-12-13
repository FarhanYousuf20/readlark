// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.SpaceResult
import com.publicshare.readlark.tts.api.GuardedSynthesizer
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/** Why a unit is being synthesized now (ARCHITECTURE §5.3). */
enum class Priority { P0_SEEK_TARGET, P1_AHEAD, P2_BACKGROUND }

/**
 * The synthesis scheduler (ARCHITECTURE §5.2 to §5.4): one engine, one coroutine, one unit at a
 * time. Every seek increments the epoch; the running job is cancelled under the same lock that
 * starts jobs, and only if it is not the new target, so a late cancel never hits the wrong job.
 * Results are content-addressed, so a stale one is still correct audio for its key.
 *
 * What it synthesizes next: the playhead's unit if it is not ready (P0), then units after the
 * playhead in order while the buffer policy wants more (P1); with [Synthesis.CHAPTER] (charging
 * and cool), the rest of the loaded parts too (P2). [synthesis] is the thermal ladder (§12): SEVERE
 * keeps only the low watermark; CRITICAL stops everything, the playhead's unit included. It never
 * touches the player: readiness reaches the player through the store (§7). A unit that fails
 * [MAX_ATTEMPTS] times joins [skipped]: its placeholder plays a short silence instead (E-TTS-04,
 * owner 5 Dec 2026).
 */
@Suppress(
    "TooManyFunctions", // the scheduler's inputs (seek, advance, parts, space, voice) and its loop
    "LongParameterList", // the book, its store and voice, a scope, the step-down callback and a clock
)
class Scheduler(
    private val docSha: String,
    private val units: BookUnits,
    private val store: SegmentStore,
    synth: Synthesizer,
    private val scope: CoroutineScope,
    /** The voice crashed twice in a row (§11.4): the engine moves to the next rung (§11.5). */
    private val onRetired: () -> Unit = {},
    /** A voice on the GPU stops while the listener touches the screen (owner, 12 Dec 2026). */
    private val touch: TouchYield = TouchYield.NONE,
    private val now: () -> Long,
) {
    private class Running(val job: Job, val unit: Int)

    private val lock = Mutex()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var running: Running? = null
    private var filling = true
    private val failures = HashMap<Int, Int>() // guarded by [lock]

    @Volatile var epoch = 0L
        private set

    @Volatile var playhead = 0
        private set

    /** C: the player's speed, user speed over render band (§5.1). */
    @Volatile var consumption = 1.0

    /** §12: how much may be synthesized; a change wakes the loop (cooling down resumes by itself). */
    @Volatile var synthesis = Synthesis.NORMAL
        set(value) {
            field = value
            wake.trySend(Unit)
        }

    @Volatile private var synth: Synthesizer = synth
    @Volatile private var renderer = renderer(synth)
    private var toldRetired = false // guarded by [lock]

    private fun renderer(voice: Synthesizer) = UnitRenderer(docSha, store, voice, now) { _space.value = it }

    /** R: rendered seconds per wall second, smoothed (§5.1). */
    val rEwma: StateFlow<Double> get() = renderer.rEwma

    /** Units R is measured on so far. */
    val measuredUnits: Int get() = renderer.samples

    private val _space = MutableStateFlow<SpaceResult>(SpaceResult.Ok)

    /** The last free-space verdict (E-STO-01 when Evicted, E-STO-02 when Full). */
    val space: StateFlow<SpaceResult> = _space

    private val _gaveUp = MutableStateFlow<Int?>(null)

    /** The last unit that failed [MAX_ATTEMPTS] times; null until one does. */
    val gaveUp: StateFlow<Int?> = _gaveUp

    private val _skipped = ConcurrentHashMap.newKeySet<SegmentKey>()

    /** Units given up on: their placeholders play silence (§7 step 3a). */
    val skipped: Set<SegmentKey> get() = _skipped

    /** The last [KEPT_LOG] units run, in order, with priority and epoch (tests and diagnostics; never text). */
    val log: MutableList<Triple<Int, Priority, Long>> = java.util.Collections.synchronizedList(mutableListOf())

    fun start(): Job = scope.launch {
        launch { yieldToTouches() }
        while (isActive) {
            if (synth.usesGpu) touch.awaitQuiet()
            val next = lock.withLock { pick() }
            if (next == null) {
                idle = true
                wake.receive()
                idle = false
            } else {
                run(next.first, next.second)
            }
        }
    }

    /** A touch stops the sentence a GPU voice is making, so the screen answers; it is made again later. */
    private suspend fun yieldToTouches() {
        touch.touches.collect {
            if (synth.usesGpu) lock.withLock { running?.job?.cancel() }
        }
    }

    /** A user seek to [unit] (§5.3): new epoch, P0 target, stale work cancelled. */
    suspend fun seek(unit: Int) {
        lock.withLock {
            epoch++
            playhead = unit.coerceIn(0, units.size)
            filling = true
            running?.takeIf { it.unit != playhead }?.job?.cancel()
        }
        wake.trySend(Unit)
    }

    /** The player moved on to [unit] by itself (no new epoch). */
    fun advanceTo(unit: Int) {
        playhead = unit.coerceIn(0, units.size) // = size: waiting for the next part
        wake.trySend(Unit)
    }

    /** A part was appended to [units]. */
    fun unitsAdded() {
        wake.trySend(Unit)
    }

    /** A segment was found incomplete on open (I2 length check): make it again. */
    fun requestAgain() {
        wake.trySend(Unit)
    }

    /**
     * A new voice (§11.5 step-down, or the listener's choice): under the lock, so no unit is made with
     * one voice under the other's key (§8.3), [rekey] re-keys the units still to make, then the running
     * unit is dropped, every count starts again, and units are made with [voice] from now on. False,
     * and nothing changed, if [rekey] declines (the moment passed).
     */
    suspend fun switchVoice(voice: Synthesizer, rekey: () -> Boolean = { true }): Boolean {
        lock.withLock {
            if (!rekey()) return false
            running?.job?.cancel()
            synth = voice
            renderer = renderer(voice)
            failures.clear()
            _skipped.clear()
            toldRetired = false
        }
        wake.trySend(Unit)
        return true
    }

    /** Frees the loop when the store has room again (after E-STO-02). */
    fun retrySpace() {
        _space.value = SpaceResult.Ok
        wake.trySend(Unit)
    }

    /**
     * True while the loop waits with nothing to make: the target reached, the book made, synthesis
     * stopped (§12) or the store full. A pre-roll wait ends then, rather than waiting for audio that
     * is not coming (audit PB-01).
     */
    @Volatile var idle = false
        private set

    /**
     * Listening seconds left from the playhead: unbounded while more parts are still to load, so a
     * wait is capped only near the end of the book (the pre-roll, owner 9 Dec 2026). Near the end,
     * made units count at their real length.
     */
    fun leftS(): Double {
        val head = playhead
        val estimated = (units.size - head) * ESTIMATED_UNIT_S
        if (!units.complete || estimated > NEAR_END_S) return Double.MAX_VALUE
        var micros = 0.0
        for (i in head until units.size) {
            val ready = store.state(units[i].key) as? SegmentState.Ready
            micros += ready?.durationUs?.toDouble() ?: (ESTIMATED_UNIT_S * MICROS)
        }
        return micros / MICROS / consumption
    }

    /**
     * Listening seconds of ready audio from the playhead on, stopping at the first gap (§5.4). A unit
     * given up on plays silence, so it is no gap.
     */
    fun aheadSeconds(): Double {
        var micros = 0L
        for (i in playhead until units.size) {
            val key = units[i].key
            val state = store.state(key) as? SegmentState.Ready
            when {
                state != null -> micros += state.durationUs
                key in _skipped -> Unit
                else -> break
            }
        }
        return micros / MICROS / consumption
    }

    /** Not ready yet, and not given up on. */
    private fun wanted(unit: Int) = unit < units.size &&
        store.state(units[unit].key) !is SegmentState.Ready && (failures[unit] ?: 0) < MAX_ATTEMPTS

    private fun pick(): Pair<Int, Priority>? {
        val head = playhead
        val remainingS = (units.size - head) * ESTIMATED_UNIT_S
        val mode = synthesis
        val target = BufferPolicy.target(remainingS, rEwma.value, consumption, mode)
        filling = when (BufferPolicy.action(aheadSeconds(), target)) {
            BufferAction.URGENT, BufferAction.FILL -> true
            BufferAction.IDLE -> false
            BufferAction.KEEP -> filling
        }
        val window = PlaylistWindow.range(head, units.size)
        val background = if (mode == Synthesis.CHAPTER) Priority.P2_BACKGROUND else Priority.P1_AHEAD
        // The window always fills (§7), except when SEVERE, where only the low watermark is kept.
        val fillWindow = mode != Synthesis.LOW_WATERMARK_ONLY
        return when {
            // Told the engine is retired: no more calls to it until the next voice arrives (PB-12).
            toldRetired || _space.value == SpaceResult.Full || mode == Synthesis.STOP -> null
            wanted(head) -> head to Priority.P0_SEEK_TARGET
            fillWindow && window.any(::wanted) -> window.first(::wanted) to Priority.P1_AHEAD
            filling -> (head + 1 until units.size).firstOrNull(::wanted)?.let { it to background }
            else -> null
        }
    }

    private suspend fun run(unit: Int, priority: Priority) {
        val job = lock.withLock {
            synchronized(log) {
                log += Triple(unit, priority, epoch)
                if (log.size > KEPT_LOG) log.removeAt(0) // audit PB-22: bounded for a long book
            }
            val r = renderer
            scope.async { r.render(units[unit]) }.also { running = Running(it, unit) }
        }
        val outcome = try {
            job.await()
        } catch (e: CancellationException) {
            if (!scope.isActive) throw e
            null // cancelled by a seek or a touch: nothing written, pick again
        }
        lock.withLock {
            if (running?.job == job) running = null
            when (outcome) {
                Render.NO_ROOM -> _space.value = SpaceResult.Full
                Render.FAILED if (synth as? GuardedSynthesizer)?.retired == true -> {
                    // Not this unit's fault: the voice is gone. The next rung makes it (§11.5).
                    if (!toldRetired) onRetired()
                    toldRetired = true
                }
                Render.FAILED -> {
                    failures[unit] = (failures[unit] ?: 0) + 1
                    if ((failures[unit] ?: 0) >= MAX_ATTEMPTS) {
                        _skipped += units[unit].key
                        _gaveUp.value = unit
                    }
                }
                Render.DONE, null -> Unit
            }
        }
    }

    companion object {
        /** [A, new] Tries per unit before the scheduler stops asking for it (a retired voice's tries do not count). */
        const val MAX_ATTEMPTS = 3

        /** Audit PB-22: how many runs [log] keeps. */
        const val KEPT_LOG = 1_024

        /** [A, new] Audio seconds per unit before durations are known (§9 learns the real figure). */
        const val ESTIMATED_UNIT_S = 4.0

        /** Beyond this much estimated audio left, the end of the book cannot cap a pre-roll wait. */
        private const val NEAR_END_S = 2 * BufferPolicy.PRE_ROLL_STRETCH_S

        private const val MICROS = 1_000_000.0
    }
}
