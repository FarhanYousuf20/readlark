// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.mediapipe

import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeech
import com.google.mediapipe.tasks.audio.texttospeech.TextToSpeechOptions
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.Pcm
import com.publicshare.readlark.tts.api.Resampler
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.tts.api.WavWriter
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/**
 * Kokoro or Phonon through MediaPipe TTS (ARCHITECTURE §11.1), writing the app's one WAV format
 * (24 kHz mono PCM16), so a fallback never changes the playback path (§11.5). One native object
 * on one thread (A4 §3); cancellation stops the native call within the unit. v1 renders at band
 * 1.0 only (§6.1): the player's time-stretch does every speed. MediaPipe's own usage logging is
 * not in the app (its telemetry library is excluded from the build) and TTS never calls it.
 *
 * Never blocks its caller (crash and ANR audit, 9 Dec 2026): starting waits by suspending, a start
 * whose caller gave up closes what it made, [close] may be called more than once, and no native
 * call runs after it.
 */
internal class MediaPipeVoice private constructor(
    override val engineId: EngineId,
    override val modelFingerprint: String,
    private val tts: TextToSpeech,
    private val thread: java.util.concurrent.ExecutorService,
    override val usesGpu: Boolean,
) : Synthesizer {
    private val dispatcher = thread.asCoroutineDispatcher()
    private val closed = AtomicBoolean(false)

    /**
     * Held for a native cancel and for the native close, so a cancel never runs during or after the
     * close (audit PB-04), and while a call is set as [active], so a late cancel never reaches the
     * call after the one it was meant for.
     */
    private val nativeLock = Any()
    private val calls = AtomicLong()

    /** The call running natively now; 0 when none. */
    private var active = 0L

    override suspend fun warmUp() {
        withContext(dispatcher) { if (!closed.get()) tts.synthesize(WARM_UP) }
    }

    override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult {
        if (renderBand != BAND) return SynthResult.Failed(SynthFailure.REJECTED)
        // The native call runs on the engine's one thread; cancelling stops it there and returns at once,
        // and a cancelled call writes nothing. The next call queues behind it on the same thread.
        val call = calls.incrementAndGet()
        val result = suspendCancellableCoroutine { cont ->
            // The native cancel may wait for the running call, so it never runs on the cancelling thread.
            cont.invokeOnCancellation { runCatching { CANCELLER.execute { cancel(call) } } }
            val queued = runCatching {
                thread.execute {
                    if (!cont.isActive) return@execute // cancelled while queued: nothing to stop or make
                    @Suppress("TooGenericExceptionCaught") // handed to the caller, who counts it as a crash
                    try {
                        check(!closed.get()) { "closed" }
                        synchronized(nativeLock) { active = call }
                        val made = try {
                            tts.synthesize(text)
                        } finally {
                            synchronized(nativeLock) { active = 0L }
                        }
                        cont.resume(made)
                    } catch (e: Throwable) {
                        cont.resumeWithException(e)
                    }
                }
            }
            // Closed meanwhile: the engine is gone, which the caller handles as this voice failing.
            queued.exceptionOrNull()?.let { cont.resumeWithException(IllegalStateException("closed", it)) }
        }
        currentCoroutineContext().ensureActive()
        // No audio for a non-empty sentence is the engine failing, as a crash would.
        return if (result.samples.isEmpty()) SynthResult.Failed(SynthFailure.CRASHED) else write(result, out)
    }

    /** Stops [call] if it is the one running natively, and the voice is open. */
    private fun cancel(call: Long) {
        synchronized(nativeLock) {
            if (!closed.get() && active == call) runCatching { tts.cancel() }
        }
    }

    private fun write(result: com.google.mediapipe.tasks.audio.texttospeech.AudioResult, out: File): SynthResult {
        val pcm = Resampler.toOutputFormat(Pcm(result.sampleRateHz, 1, pcm16(result.samples)))
        WavWriter.write(out, pcm)
        return SynthResult.Ok(pcm.durationUs / MICROS_PER_MS)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return // once: a second close would be refused by the executor
        // After any call already queued; nothing queued after it runs natively, and no cancel during it.
        runCatching { thread.execute { synchronized(nativeLock) { runCatching { tts.close() } } } }
        thread.shutdown()
    }

    companion object {
        private const val BAND = 1.0f
        private const val WARM_UP = "Hello."
        private const val MICROS_PER_MS = 1000L
        private const val PCM16_MAX = 32767f

        /**
         * MediaPipe's target bucket. 0, not the sample's 64: on the owner's phone (Mali-G57) Kokoro made
         * audio 29% faster at 0 (R 0.75 against 0.58, alternating runs, 10 Dec 2026), still on the GPU.
         */
        private const val TARGET_BUCKET = 0

        /** One thread for native cancels, so a cancelling thread (often the main one) never waits. */
        private val CANCELLER = Executors.newSingleThreadExecutor { Thread(it, "natural-voice-cancel") }

        /**
         * Starts the engine on its own thread: model load and native setup, about 9 s for Kokoro on a
         * budget phone, so the caller suspends and never blocks (the ANR of 9 Dec 2026). The native start
         * cannot be interrupted: if the caller is cancelled meanwhile, the engine is closed when it is
         * ready. Throws if it cannot start (E-TTS-01).
         */
        suspend fun open(engine: NaturalEngine, model: InstalledModel, bucket: Int? = null): MediaPipeVoice {
            val thread = Executors.newSingleThreadExecutor { Thread(it, "natural-voice") }
            val tts = suspendCancellableCoroutine { cont ->
                thread.execute {
                    @Suppress("TooGenericExceptionCaught") // any start failure is E-TTS-01, handed to the caller
                    val made = try {
                        TextToSpeech.create(options(engine, model, bucket ?: TARGET_BUCKET))
                    } catch (e: Throwable) {
                        thread.shutdown()
                        cont.resumeWithException(IllegalStateException("${engine.id} did not start", e))
                        return@execute
                    }
                    cont.resume(made) { _, unused, _ ->
                        unused.close() // the caller gave up while it started
                        thread.shutdown()
                    }
                }
            }
            return MediaPipeVoice(EngineId(engine.id), fingerprintOf(engine, model.sha256), tts, thread, engine.gpu)
        }

        private fun options(engine: NaturalEngine, model: InstalledModel, bucket: Int) = TextToSpeechOptions(
            baseOptions = BaseOptions.builder()
                .setModelAssetPath(model.file.absolutePath)
                .setDelegate(if (engine.gpu) Delegate.GPU else Delegate.CPU)
                .build(),
            defaultVoiceId = engine.voiceId,
            defaultLocale = null,
            speakingRate = BAND,
            targetBucket = bucket,
            cacheDirectory = model.cacheDir.absolutePath,
        )

        /** Float samples in [-1, 1] to PCM16, clipped. */
        internal fun pcm16(samples: FloatArray): ShortArray =
            ShortArray(samples.size) { i -> (samples[i].coerceIn(-1f, 1f) * PCM16_MAX).roundToInt().toShort() }
    }
}
