// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.tts.api.DefaultVoice
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.Tier
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.tts.api.VoiceBenchmark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import kotlin.math.ceil

/** Why the benchmark has not started (U4 VO3: a hot phone waits and says so). */
enum class BenchmarkHold {
    /** Thermal status SEVERE or worse: R would be measured hot. */
    HOT,

    /** A natural voice is reading: its synthesis would share the processor, skew R and hold a second model. */
    PLAYING,

    /** The app is not on screen (U4 VO3: "with the screen on"). */
    AWAY,
}

/** What VO3 shows (F05, U4). */
sealed interface BenchmarkState {
    data object Idle : BenchmarkState

    data class Waiting(val voice: String, val why: BenchmarkHold) : BenchmarkState

    /**
     * [voice] cannot run on this phone: Kokoro's GPU engine failed to start after its download, so
     * its file is gone and VO3 shows E-DL-05 (owner, 8 Dec 2026).
     */
    data class NotCompatible(val voice: String) : BenchmarkState

    /** A rung's engine is starting (and warming up), before its share of the 15 s (owner, 8 Dec 2026). */
    data class Starting(val voice: String) : BenchmarkState

    /** "Testing this voice on your phone…": [fraction] of the 15 s of speaking gone, [secondsLeft] to go. */
    data class Running(val voice: String, val fraction: Float, val secondsLeft: Int) : BenchmarkState

    /**
     * The result for [voice] at its best rung (U1 F5): [liveAt1x] is "Live" (offered as the default,
     * "keeps up to [liveLimitTenths] live"); otherwise "Prepare-ahead only". [measured] is false when
     * no rung gave a rate: it stays "not measured" (F04), Live up to 1.0x.
     */
    data class Done(
        val voice: String,
        val liveAt1x: Boolean,
        val liveLimitTenths: Int?,
        val measured: Boolean,
    ) : BenchmarkState {
        /** Live at 1.0x as the default voice counts it: an unmeasured voice counts as Live (§11.3). */
        val countsAsLive: Boolean get() = liveAt1x || !measured
    }
}

/**
 * Which engine rungs were benchmarked at which app and model version ([EngineProvider.version]), so
 * the benchmark runs again after a model or app update (F05). In `noBackupFilesDir` (A3): rebuilt by
 * use, never backed up. Files hold engine ids and versions only.
 */
class BenchmarkMarks(private val dir: File) {
    fun due(provider: EngineProvider): Boolean = read(provider) != provider.version

    /** The voice was removed: a reinstall measures it again (F05). */
    fun forget(provider: EngineProvider) {
        File(dir, name(provider)).delete()
    }

    fun done(provider: EngineProvider) {
        dir.mkdirs()
        val tmp = File(dir, name(provider) + ".tmp")
        tmp.writeText(provider.version)
        if (!tmp.renameTo(File(dir, name(provider)))) tmp.delete()
    }

    @Suppress("SwallowedException") // unreadable is the same as never measured: measure again
    private fun read(provider: EngineProvider): String? = try {
        File(dir, name(provider)).takeIf { it.isFile }?.readText()
    } catch (e: IOException) {
        null
    }

    private fun name(provider: EngineProvider) =
        provider.engineId.value.map { if (it.isLetterOrDigit() || it == '-') it else '_' }.joinToString("")
}

/** One `benchmark_result` line (B1 events: voice, R per band, ram_mb, device_model). */
/** One rung's `benchmark_result`: [ms] in all (start, warm-up, speaking, close), [speakMs] on the 15 s clock. */
data class BenchmarkLine(
    val voice: String,
    val engine: String,
    val rates: Map<Int, Double>?,
    val ms: Long,
    val speakMs: Long = 0,
)

/**
 * The benchmark (ARCHITECTURE §11.3, F05): after a natural voice installs, and after a model or app
 * update, each of its rungs on this phone is started and measured, all within 15 s, and R_cool is
 * stored per band (A3 `EngineCapability`), which the speed tiers (I8) and the default voice read.
 * It waits while the phone is hot, a book plays or the app is off screen. "Test again" runs it
 * for any voice, the phone's included.
 */
@Suppress(
    "LongParameterList", // its collaborators, each a seam for the tests
    "TooManyFunctions", // its triggers (watch, Test again, forget) and the run's steps, one small function each
)
class VoiceBenchmarks(
    private val registry: EngineRegistry,
    private val store: CapabilityStore,
    private val marks: BenchmarkMarks,
    private val hold: () -> BenchmarkHold?,
    private val clockMs: () -> Long,
    private val scratch: File,
    private val scope: CoroutineScope,
    private val log: (BenchmarkLine) -> Unit = {},
    private val pause: suspend (Long) -> Unit = { delay(it) },
    /** A rung's engine would not start: true if that makes its voice not compatible here (Kokoro's GPU). */
    private val startFailed: suspend (EngineProvider) -> Boolean = { false },
    /** Just before measuring: frees a paused book's natural voice, so two engines never run at once. */
    private val beforeRun: suspend () -> Unit = {},
) {
    private val mutex = Mutex()

    /** [measure]'s answer, by identity, when the rung's failed start made its voice not compatible. */
    private val notCompatible: Map<Int, Double> = HashMap()
    private val _state = MutableStateFlow<BenchmarkState>(BenchmarkState.Idle)
    val state: StateFlow<BenchmarkState> = _state
    private val _results = MutableSharedFlow<BenchmarkState.Done>(extraBufferCapacity = RESULTS_BUFFER)

    /** Each finished run's result, as it finishes (F11 step 8 offers Switch only on a Live one). */
    val results: SharedFlow<BenchmarkState.Done> = _results

    /** At start, and on every install: every natural voice whose rungs are due. */
    fun watch(installs: Flow<Any>): Job = scope.launch {
        runDue()
        installs.collect { runDue() }
    }

    /** [voice] was removed: its rungs are due again once it is reinstalled. */
    fun forget(voice: String) = registry.providers.filter { it.voice == voice }.forEach(marks::forget)

    /** The voice being measured now and its work, so a removal can stop it (audit DS-11). */
    @Volatile private var measuring: Pair<String, Job>? = null

    /**
     * [voices] are being removed (audit DS-11): their running test stops now, and [rungs] passes them
     * over while they are withheld, so none starts again on files that are going.
     */
    fun stopFor(voices: Set<String>) {
        measuring?.takeIf { it.first in voices }?.second?.cancel()
    }

    /** VO1 "Test again": [voice] measured now, whatever is stored. */
    fun testAgain(voice: String): Job = scope.launch { run(voice, force = true) }

    suspend fun runDue() {
        val voices = registry.providers.filter { it.fingerprint != null }.map { it.voice }.distinct()
        voices.forEach { run(it, force = false) }
    }

    /**
     * Measures [voice]'s rungs that are due (all of them when [force]d). A hold that starts during the
     * run (Play, heat, leaving the screen) stops it; it waits and starts again, and rungs measured
     * before the stop are not measured twice unless forced. Null when nothing was due.
     */
    suspend fun run(voice: String, force: Boolean): BenchmarkState.Done? = mutex.withLock {
        var redo = force
        while (rungs(voice, redo).isNotEmpty()) {
            waitUntilClear(voice)
            val rungs = rungs(voice, redo) // what is installed may have changed while it waited
            if (rungs.isEmpty()) break
            when (val outcome = attempt(voice, rungs)) {
                is BenchmarkState.Done -> return outcome.also { _state.value = it; _results.tryEmit(it) }
                is BenchmarkState.NotCompatible -> return null.also { _state.value = outcome }
                else -> Unit // a hold stopped it
            }
            redo = false // interrupted: only what is still due
        }
        _state.value = BenchmarkState.Idle
        null
    }

    /**
     * One run of at most 15 s of speaking, each engine's start not counted: [BenchmarkState.Done], or
     * [BenchmarkState.NotCompatible], or null if a hold stopped it.
     */
    private suspend fun attempt(voice: String, rungs: List<EngineProvider>): BenchmarkState? = coroutineScope {
        beforeRun()
        val speaking = SpeakingClock(clockMs, VoiceBenchmark.TOTAL_MS)
        val work = async { measureAll(rungs, speaking) }
        measuring = voice to work
        val ticker = launch { tick(voice, speaking, work) }
        val best = try {
            work.await()
        } catch (e: CancellationException) {
            if (!isActive) throw e // the caller's own cancellation
            ticker.cancel()
            return@coroutineScope null
        } finally {
            measuring = null
        }
        ticker.cancel()
        if (best == NOT_COMPATIBLE) return@coroutineScope BenchmarkState.NotCompatible(voice)
        BenchmarkState.Done(
            voice,
            liveAt1x = Tiers.tier(best, DefaultVoice.AT_TENTHS) == Tier.LIVE,
            liveLimitTenths = Tiers.liveLimitTenths(best),
            measured = best != null,
        )
    }

    private suspend fun rungs(voice: String, force: Boolean): List<EngineProvider> =
        registry.providers.filter {
            it.voice == voice && it.voice !in registry.withheld && it.isAvailable() && !registry.steppedDown(it) &&
                (force || marks.due(it))
        }

    /** Each rung in ladder order, the speaking time left shared equally; the first measured rung's R at band 1.0. */
    private suspend fun measureAll(rungs: List<EngineProvider>, speaking: SpeakingClock): Double? {
        var best: Double? = null
        for ((i, provider) in rungs.withIndex()) {
            val rates = measure(provider, speaking, rungsLeft = rungs.size - i)
            if (rates === notCompatible) return NOT_COMPATIBLE
            if (best == null) best = rates?.get(BAND_1X)
        }
        return best
    }

    // Any failure of one rung leaves it unmeasured; the next rung still gets its turn. Its message may
    // hold a path, so only the outcome is logged.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun measure(provider: EngineProvider, speaking: SpeakingClock, rungsLeft: Int): Map<Int, Double>? {
        val began = clockMs()
        // The engine starts and warms up off the clock: on a budget phone Kokoro takes about 9 s to
        // start, which left its share of the 15 s no time to speak (owner, 8 Dec 2026).
        val synth = registry.open(provider)
        if (synth == null && startFailed(provider)) {
            log(BenchmarkLine(provider.voice, provider.engineId.value, null, clockMs() - began))
            return notCompatible
        }
        var speakMs = 0L
        val rates = try {
            synth?.let { s ->
                s.warmUp()
                val bands = s.renderBands.map { Math.round(it * TENTHS) }
                val until = speaking.begin(rungsLeft)
                VoiceBenchmark(clockMs).measure(s, bands, until, scratch.apply { mkdirs() })?.also { r ->
                    r.forEach { (band, rate) -> store.save(provider.engineId.value, s.modelFingerprint, band, rate) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            speakMs = speaking.end()
            synth?.close()
        }
        // A rung that failed is tried again next time; a mark that cannot be written (a full disk) only
        // means it is measured again, never a crash (crash and ANR audit, 9 Dec 2026).
        if (rates != null) runCatching { marks.done(provider) }
        log(BenchmarkLine(provider.voice, provider.engineId.value, rates, clockMs() - began, speakMs))
        return rates
    }

    private suspend fun waitUntilClear(voice: String) {
        while (true) {
            val why = hold() ?: return
            _state.value = BenchmarkState.Waiting(voice, why)
            pause(HOLD_POLL_MS)
        }
    }

    private suspend fun tick(voice: String, speaking: SpeakingClock, work: Job) {
        while (true) {
            if (hold() != null) return work.cancel()
            val gone = speaking.gone()
            val left = (VoiceBenchmark.TOTAL_MS - gone).coerceAtLeast(0)
            _state.value = if (speaking.starting) {
                BenchmarkState.Starting(voice)
            } else {
                BenchmarkState.Running(
                    voice,
                    (gone.toFloat() / VoiceBenchmark.TOTAL_MS).coerceIn(0f, 1f),
                    ceil(left / MS_PER_S).toInt(),
                )
            }
            pause(TICK_MS)
        }
    }

    private companion object {
        const val BAND_1X = 10
        const val TENTHS = 10
        const val MS_PER_S = 1000.0

        const val TICK_MS = 250L
        const val HOLD_POLL_MS = 2_000L
        const val RESULTS_BUFFER = 8

        /** [measureAll]'s answer when a rung's failed start made the voice not compatible. */
        const val NOT_COMPATIBLE = -1.0
    }
}

/**
 * The benchmark's 15 s count speaking only (owner, 8 Dec 2026): [begin] starts a rung's share once
 * its engine has started, [end] stops the clock, and [gone] is the speaking time used so far.
 */
private class SpeakingClock(private val clockMs: () -> Long, private val totalMs: Long) {
    @Volatile private var spentMs = 0L
    @Volatile private var sinceMs: Long? = null

    /** True while no rung is speaking: an engine is starting, or between rungs. */
    val starting: Boolean get() = sinceMs == null

    /** Starts the clock; returns when this rung's share, the time left over [rungsLeft], ends. */
    fun begin(rungsLeft: Int): Long {
        val now = clockMs()
        sinceMs = now
        return now + (totalMs - spentMs).coerceAtLeast(0) / rungsLeft
    }

    /** Stops the clock; returns this rung's speaking time (0 if it never began). */
    fun end(): Long {
        val rung = sinceMs?.let { clockMs() - it } ?: 0
        spentMs += rung
        sinceMs = null
        return rung
    }

    fun gone(): Long = spentMs + (sinceMs?.let { clockMs() - it } ?: 0)
}
