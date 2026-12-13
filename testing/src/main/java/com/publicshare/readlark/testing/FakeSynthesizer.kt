// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A synthesizer with a chosen real-time factor (TEST_STRATEGY §1). A call takes
 * `audio length / realTimeFactor` of coroutine time, plus [extraDelay], then writes a silent
 * 24 kHz mono PCM16 WAV of that audio length. Use it under `runTest` so the delays are virtual.
 *
 * - [realTimeFactor] is R: seconds of audio per second of wall time (ARCHITECTURE §5.1). It can be
 *   changed mid-test, as thermal throttling would.
 * - [failure] decides, by call number (from 0), whether a call fails instead (a crash, E-TTS-01/02).
 * - Audio length is [charsPerSecond] at 1x, divided by the render band.
 * - Cancellation during the delay writes nothing, as a real engine must (A4 §3).
 * - With [audible], the file is a tone rather than silence, so pacing (§5.5) keeps its length.
 * - [usesGpu] makes it yield to touches, as Kokoro on the GPU does ([Synthesizer.usesGpu]).
 */
@Suppress("LongParameterList") // a fake's settings, each with a default; tests name the ones they need
class FakeSynthesizer(
    @Volatile var realTimeFactor: Double = 2.0,
    override val engineId: EngineId = EngineId("fake"),
    override val modelFingerprint: String = "fake-model-1",
    private val warmUpDelay: Duration = Duration.ZERO,
    private val charsPerSecond: Double = DEFAULT_CHARS_PER_SECOND,
    private val extraDelay: (call: Int) -> Duration = { Duration.ZERO },
    private val failure: (call: Int) -> SynthFailure? = { null },
    private val audible: Boolean = false,
    override val usesGpu: Boolean = false,
) : Synthesizer {
    /** Every call in order: the text, band and how it ended (null while running or cancelled). */
    data class Call(val text: String, val renderBand: Float, var result: SynthResult? = null)

    private val _calls = mutableListOf<Call>()
    val calls: List<Call> get() = synchronized(_calls) { _calls.toList() }

    var warmedUp = false
        private set
    var closed = false
        private set

    override suspend fun warmUp() {
        delay(warmUpDelay)
        warmedUp = true
    }

    override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult {
        check(!closed) { "synthesize after close" }
        require(renderBand > 0f) { "renderBand must be positive" }
        val call = Call(text, renderBand)
        val index = synchronized(_calls) { _calls += call; _calls.size - 1 }
        val audioMs = audioMillis(text, renderBand)
        delay((audioMs / realTimeFactor).roundToLong().milliseconds + extraDelay(index))
        val result = failure(index)?.let { SynthResult.Failed(it) } ?: run {
            if (audible) TestWav.writeTone(out, audioMs) else TestWav.writeSilence(out, audioMs)
            SynthResult.Ok(audioMs)
        }
        call.result = result
        return result
    }

    /** The audio length this fake gives [text] at [renderBand]. */
    fun audioMillis(text: String, renderBand: Float): Long =
        (text.length / charsPerSecond / renderBand * MILLIS).roundToLong().coerceAtLeast(1)

    override fun close() {
        closed = true
    }

    companion object {
        const val DEFAULT_CHARS_PER_SECOND = 15.0
        private const val MILLIS = 1000

        /** Random extra delays up to [max], the same for the same [seed] (command race fuzz, §18). */
        fun randomDelays(seed: Int, max: Duration): (Int) -> Duration {
            val random = Random(seed)
            val delays = HashMap<Int, Duration>()
            return { call -> synchronized(delays) { delays.getOrPut(call) { max * random.nextDouble() } } }
        }

        /** Fails the calls whose numbers are in [calls] with [reason]. */
        fun failOn(vararg calls: Int, reason: SynthFailure = SynthFailure.CRASHED): (Int) -> SynthFailure? =
            { call -> if (call in calls) reason else null }
    }
}
