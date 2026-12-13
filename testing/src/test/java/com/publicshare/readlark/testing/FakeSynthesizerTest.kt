// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class FakeSynthesizerTest {
    @TempDir lateinit var dir: File

    private val thirtyChars = "The engine did not roar; it h." // 30 chars: 2 s of audio at 1x

    @Test fun takesAudioLengthOverRAndWritesAWav() = runTest {
        val synth = FakeSynthesizer(realTimeFactor = 0.5)
        val out = File(dir, "a.wav")
        val result = synth.synthesize(thirtyChars, renderBand = 1f, out = out)
        assertEquals(SynthResult.Ok(2_000), result)
        assertEquals(4_000, currentTime) // 2 s of audio at R = 0.5
        assertEquals(2_000, TestWav.durationMillis(out))
        assertEquals(TestWav.HEADER_BYTES + 2_000 * 48L, out.length())
    }

    @Test fun theFasterBandRendersShorterAudio() = runTest {
        val synth = FakeSynthesizer(realTimeFactor = 1.0)
        val result = synth.synthesize(thirtyChars, renderBand = 1.5f, out = File(dir, "b.wav"))
        assertEquals(SynthResult.Ok(1_333), result)
    }

    @Test fun crashesOnTheChosenCallAndAddsDelays() = runTest {
        val synth = FakeSynthesizer(
            realTimeFactor = 2.0,
            extraDelay = { if (it == 0) 500.milliseconds else 0.milliseconds },
            failure = FakeSynthesizer.failOn(1),
        )
        assertEquals(SynthResult.Ok(2_000), synth.synthesize(thirtyChars, 1f, File(dir, "1.wav")))
        assertEquals(1_500, currentTime)
        assertEquals(SynthResult.Failed(SynthFailure.CRASHED), synth.synthesize(thirtyChars, 1f, File(dir, "2.wav")))
        assertFalse(File(dir, "2.wav").exists())
    }

    @Test fun cancellingMidCallWritesNothing() = runTest {
        val synth = FakeSynthesizer(realTimeFactor = 1.0)
        val out = File(dir, "c.wav")
        val job = launch { synth.synthesize(thirtyChars, 1f, out) }
        advanceTimeBy(1_000)
        job.cancel()
        assertFalse(out.exists())
        assertEquals(null, synth.calls.single().result)
    }

    @Test fun randomDelaysRepeatForTheSameSeed() {
        val a = FakeSynthesizer.randomDelays(seed = 7, max = 100.milliseconds)
        val b = FakeSynthesizer.randomDelays(seed = 7, max = 100.milliseconds)
        assertEquals((0..9).map(a), (0..9).map(b))
    }
}
