// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.system

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.WavReader
import com.publicshare.readlark.tts.api.WavWriter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.sqrt

/** P4-07 on a device: the phone's own voice, offline, as whole 24 kHz mono WAVs (§5.5, §11.1). */
@RunWith(AndroidJUnit4::class)
class SystemVoiceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "voice-test").apply { mkdirs() }

    @Test fun anOfflineEnglishVoiceSpeaksWhole24kMonoWavs() = runBlocking {
        val provider = SystemVoiceProvider(context)
        assertTrue("an offline English system voice", provider.isAvailable())
        val voice = provider.create()
        try {
            assertTrue(voice.engineId.value, voice.engineId.value.startsWith(SystemVoiceProvider.PREFIX))
            assertTrue(voice.modelFingerprint, FINGERPRINT.matches(voice.modelFingerprint))
            println("P4-07 phone voice: ${voice.engineId.value} ${voice.modelFingerprint}")

            // §6.1: v1 renders at the 1.0 band only; the player does every speed. A faster band is
            // refused rather than rendered at whatever rate the engine makes of it (decision log).
            assertEquals(listOf(1.0f), voice.renderBands)
            speak(voice, 1.0f, "normal.wav")
            val faster = voice.synthesize(SENTENCE, FASTER_BAND, File(dir, "faster.wav"))
            assertEquals(SynthResult.Failed(SynthFailure.REJECTED), faster)
        } finally {
            voice.close()
            dir.deleteRecursively()
        }
    }

    /** Speaks a sentence at [band]; checks the file; returns it and its length in ms. */
    private suspend fun speak(voice: SystemVoiceSynthesizer, band: Float, name: String): Pair<File, Long> {
        val out = File(dir, name)
        val result = voice.synthesize(SENTENCE, band, out)
        assertTrue("synthesis: $result", result is SynthResult.Ok)
        val ms = (result as SynthResult.Ok).durationMs
        assertEquals(WavWriter.HEADER_BYTES + (out.length() - WavWriter.HEADER_BYTES), out.length())
        val pcm = WavReader.read(out)
        assertEquals(AudioFormat.SAMPLE_RATE, pcm.sampleRate)
        assertEquals(1, pcm.channels)
        assertTrue("speech, not silence", rms(pcm.samples) > SILENCE)
        assertTrue("a sentence lasts a while: $ms ms", ms > MIN_MS)
        assertTrue("no leftover engine file", dir.listFiles().orEmpty().none { it.name.endsWith(".raw") })
        return out to ms
    }

    private fun rms(s: ShortArray) = sqrt(s.sumOf { it.toDouble() * it } / s.size.coerceAtLeast(1))

    private companion object {
        const val SENTENCE = "The lighthouse keeper wrote everything down that night, by candle."
        val FINGERPRINT = Regex("[a-z0-9_.]+:\\d+:.+")
        const val FASTER_BAND = 1.5f
        const val SILENCE = 100.0
        const val MIN_MS = 1_000L
    }
}
