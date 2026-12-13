// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.mediapipe

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.WavReader
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * P5-01: one sentence renders on an arm64 phone with each natural voice, in the app's one WAV
 * format. The models come from the device's staging folder (`scripts/push-models.sh <dir> --stage`).
 */
@RunWith(AndroidJUnit4::class)
class MediaPipeVoiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.filesDir, "models")

    /** The staged model, copied into this app's own files (an app cannot read the staging folder). */
    private fun model(file: String): InstalledModel {
        val copy = File(dir, file)
        val bytes = SIZES.getValue(file)
        if (copy.length() != bytes) {
            dir.mkdirs()
            val staged = "$STAGED/$file"
            val listed = shell("ls $staged")
            assertTrue("stage $file first: scripts/push-models.sh <dir> --stage", staged in listed)
            shell("run-as ${context.packageName} cp $staged ${copy.absolutePath}")
            val deadline = System.currentTimeMillis() + COPY_MS
            while (copy.length() != bytes && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MS)
            assertEquals("whole copy of $file", bytes, copy.length())
        }
        return InstalledModel(copy, "test", File(context.cacheDir, "mp-$file").apply { mkdirs() })
    }

    private fun shell(command: String): String =
        instrumentation.uiAutomation.executeShellCommand(command).let { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.reader().readText() }
        }

    private fun renders(engine: NaturalEngine, file: String) = runBlocking {
        assertTrue("this test needs an arm64 phone or emulator", MediaPipeProvider.arm64())
        val voice = MediaPipeVoice.open(engine, model(file))
        voice.use {
            val out = File(context.cacheDir, "${engine.id}.wav")
            val result = it.synthesize("The quick brown fox jumps over the lazy dog.", 1.0f, out)
            assertTrue("$result", result is SynthResult.Ok)
            val pcm = WavReader.read(out)
            assertEquals(AudioFormat.SAMPLE_RATE, pcm.sampleRate)
            assertEquals(1, pcm.channels)
            val seconds = pcm.durationUs / 1e6
            assertTrue("about 2-5 s of speech, got $seconds", seconds in 1.5..6.0)
            assertTrue("not silence", pcm.samples.any { s -> abs(s.toInt()) > SILENCE })
            assertEquals(SynthResult.Failed(SynthFailure.REJECTED), it.synthesize("Hi.", 1.5f, out))

            // A5 AT-05 / CLAUDE.md 3: MediaPipe's own logging never carries the book's text.
            shell("logcat -c")
            val marked = it.synthesize("The $MARKER walked along the quiet river bank.", 1.0f, out)
            assertTrue("$marked", marked is SynthResult.Ok)
            assertFalse("the sentence reached logcat", MARKER in shell("logcat -d -v raw"))

            // A long sentence (a PDF paragraph with no full stop) still renders whole.
            val long = List(12) { "and the river ran on past the mill" }.joinToString(", ") + "."
            val longResult = it.synthesize(long, 1.0f, out)
            assertTrue("$longResult", longResult is SynthResult.Ok && longResult.durationMs > 15_000)
        }
    }

    @Test fun phononRendersASentence() = renders(NaturalEngine.PHONON_CPU, "phonon_int8.litertlm")

    @Test fun kokoroOnTheGpuRendersASentence() = renders(NaturalEngine.KOKORO_GPU, KOKORO)

    // No Kokoro CPU rung since 8 Dec 2026 (owner: on the CPU it does not sound good), so no CPU render test.

    @Test fun cancellingStopsTheCallAndWritesNothing() = runBlocking {
        val voice = MediaPipeVoice.open(NaturalEngine.PHONON_CPU, model("phonon_int8.litertlm"))
        voice.use {
            val out = File(context.cacheDir, "cancelled.wav").apply { delete() }
            val long = List(30) { "a sentence that goes on for quite a while" }.joinToString(", ") + "."
            withTimeout(TIMEOUT_MS) {
                val call = async { it.synthesize(long, 1.0f, out) }
                delay(CANCEL_AFTER_MS)
                call.cancel()
                call.join()
            }
            assertFalse("a cancelled call writes nothing", out.exists())
        }
    }

    private companion object {
        const val STAGED = "/data/local/tmp/readlark-models"
        const val MARKER = "Quillfeather"
        const val COPY_MS = 120_000L
        const val POLL_MS = 200L

        /** As in the bundled manifest (A4 §1). */
        val SIZES = mapOf("kokoro_int8_gpu_fp16.litertlm" to 294_750_530L, "phonon_int8.litertlm" to 87_205_888L)

        const val KOKORO = "kokoro_int8_gpu_fp16.litertlm"
        const val SILENCE = 200
        const val TIMEOUT_MS = 20_000L
        const val CANCEL_AFTER_MS = 300L
    }
}
