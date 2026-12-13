// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** F05-AT06 (on the JVM): the benchmark measures R = audio / wall and keeps to its deadline. */
class VoiceBenchmarkTest {
    @TempDir lateinit var dir: File

    private var now = 0L

    /** An engine that makes [audioMs] of audio per call at [r] times real time; fails call [failAt]. */
    private inner class Timed(
        private val r: Double,
        private val audioMs: Long = 2_000,
        val failAt: Int = -1,
    ) : Synthesizer {
        override val engineId = EngineId("kokoro-gpu")
        override val modelFingerprint = "sha"
        var calls = 0
        val bands = mutableListOf<Float>()

        override suspend fun warmUp() = Unit

        override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult {
            bands += renderBand
            now += (audioMs / r).toLong()
            out.writeText("wav")
            return if (calls++ == failAt) SynthResult.Failed(SynthFailure.CRASHED) else SynthResult.Ok(audioMs)
        }

        override fun close() = Unit
    }

    private fun bench() = VoiceBenchmark({ now })

    @Test fun measuresAudioOverWall() = runBlocking {
        val engine = Timed(r = 2.5)
        val rates = bench().measure(engine, listOf(10), deadlineMs = 5_000, scratch = dir)!!
        assertEquals(2.5, rates.getValue(10), 1e-9)
        assertTrue(engine.calls >= 2)
        assertTrue(dir.listFiles().orEmpty().isEmpty(), "its audio is deleted")
    }

    @Test fun neverStartsACallThatWouldPassTheDeadline() = runBlocking {
        for (r in listOf(0.4, 0.7, 1.0, 1.9, 3.3, 6.0)) {
            now = 0
            bench().measure(Timed(r), listOf(10), deadlineMs = VoiceBenchmark.TOTAL_MS, scratch = dir)
            val oneCall = (2_000 / r).toLong()
            assertTrue(now <= VoiceBenchmark.TOTAL_MS || now == oneCall, "r=$r ended at $now ms")
        }
    }

    @Test fun sharesTheTimeBetweenBands() = runBlocking {
        val engine = Timed(r = 4.0) // 500 ms a call
        val rates = bench().measure(engine, listOf(10, 15), deadlineMs = 4_000, scratch = dir)!!
        assertEquals(setOf(10, 15), rates.keys)
        assertEquals(4, engine.bands.count { it == 1.0f })
        assertEquals(4, engine.bands.count { it == 1.5f })
        assertTrue(now <= 4_000)
    }

    @Test fun aFailedCallMeansNotMeasured() = runBlocking {
        assertNull(bench().measure(Timed(r = 2.0, failAt = 1), listOf(10), 5_000, dir))
    }

    @Test fun noTimeLeftMeansNoRateForThatBand() = runBlocking {
        now = 6_000
        assertEquals(emptyMap<Int, Double>(), bench().measure(Timed(r = 2.0), listOf(10), 5_000, dir))
    }
}
