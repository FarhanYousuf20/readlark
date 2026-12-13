// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.Resampler
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.tts.api.V1_RENDER_BANDS
import com.publicshare.readlark.tts.api.WavReader
import com.publicshare.readlark.tts.api.WavWriter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * The phone's own voice (ARCHITECTURE §11.1, F05): Android `TextToSpeech.synthesizeToFile`, then
 * resampled to 24 kHz mono. Offline voices only (`isNetworkConnectionRequired` false), so it
 * works on day one in airplane mode (FR-VOC-01). Never logs the text it speaks (A6).
 */
class SystemVoiceProvider(private val context: Context) : EngineProvider {
    // Asked once, then on each start (off the main thread): the getter is read often, and each
    // `queryIntentServices` is a binder call (crash and ANR audit, 9 Dec 2026).
    @Volatile private var enginePackage: String? = null

    override val engineId: EngineId
        get() = EngineId(PREFIX + (enginePackage ?: defaultEngine().also { enginePackage = it } ?: NONE))

    /** One voice whichever engine the phone uses: what the default voice setting names (F05). */
    override val voice: String = VOICE

    override suspend fun isAvailable(): Boolean {
        enginePackage = defaultEngine() // the listener may have chosen another TTS engine since
        val tts = start(context) ?: return false
        return try {
            awaitVoice(tts) != null
        } finally {
            tts.shutdown()
        }
    }

    @Suppress("TooGenericExceptionCaught") // any failure, cancellation included, unbinds the engine, then goes on
    override suspend fun create(): SystemVoiceSynthesizer {
        val tts = checkNotNull(start(context)) { "no text-to-speech engine" }
        try {
            val voice = checkNotNull(awaitVoice(tts)) { "no offline English voice" }
            tts.voice = voice
            // Audit PB-11: the same id the provider gives, so a voice test's R_cool is found again (I8).
            val id = enginePackage ?: defaultEngine().also { enginePackage = it } ?: NONE
            val pkg = tts.defaultEngine ?: id
            return SystemVoiceSynthesizer(tts, EngineId(PREFIX + id), fingerprint(pkg, voice))
        } catch (e: Throwable) {
            tts.shutdown() // no voice, or the caller gave up: the engine's service is not left bound
            throw e
        }
    }

    /**
     * The engine [TextToSpeech] starts: the listener's choice in Settings if it is installed, else the
     * first installed engine (audit PB-11: the first one alone named another engine than the one that
     * speaks on phones with two, so R_cool was stored under one id and looked up under the other).
     */
    private fun defaultEngine(): String? {
        val intent = android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val installed = context.packageManager.queryIntentServices(intent, 0).mapNotNull { it.serviceInfo?.packageName }
        val chosen = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        return chosen?.takeIf { it in installed } ?: installed.firstOrNull()
    }

    /** §8.3: engine package, its versionCode and the voice name, so an engine update makes new keys. */
    @Suppress("SwallowedException") // An engine we cannot look up gets versionCode 0 in its fingerprint.
    private fun fingerprint(pkg: String, voice: Voice): String {
        val code = try {
            val info = context.packageManager.getPackageInfo(pkg, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else 0L
        } catch (e: PackageManager.NameNotFoundException) {
            0L
        }
        return "$pkg:$code:${voice.name}"
    }

    companion object {
        const val PREFIX = "system:"
        private const val NONE = "none"

        /** [EngineProvider.voice] for the phone's voice. */
        const val VOICE = "system"

        /** Starts the default engine; null if there is none or it fails to start (E-TTS-03). */
        suspend fun start(context: Context): TextToSpeech? = withContext(Dispatchers.Main) {
            lateinit var tts: TextToSpeech
            // Audit PB-11: an engine that never answers is no engine (E-TTS-03), not a wait forever.
            val status = withTimeoutOrNull(START_WAIT_MS) {
                suspendCancellableCoroutine { cont ->
                    tts = TextToSpeech(context.applicationContext) { if (cont.isActive) cont.resume(it) }
                    cont.invokeOnCancellation { tts.shutdown() }
                }
            }
            if (status == TextToSpeech.SUCCESS) tts else null.also { if (status != null) tts.shutdown() }
        }

        /** [A, new] How long a text-to-speech engine may take to start. */
        const val START_WAIT_MS = 10_000L

        /**
         * [pickVoice], waiting up to [VOICE_WAIT_MS] for one: just after the phone starts, an engine
         * can report itself ready before it has loaded its voice list, and an empty list then must
         * not become E-TTS-03 (seen on the API 36 emulator after a cold boot).
         */
        suspend fun awaitVoice(tts: TextToSpeech): Voice? {
            val deadline = System.currentTimeMillis() + VOICE_WAIT_MS
            var voice = pickVoice(tts)
            while (voice == null && System.currentTimeMillis() < deadline) {
                delay(VOICE_POLL_MS)
                voice = pickVoice(tts)
            }
            return voice
        }

        /** [A, new] How long a started engine may take to list its voices. */
        const val VOICE_WAIT_MS = 3_000L
        private const val VOICE_POLL_MS = 200L

        /**
         * An installed, offline English voice: en-US first, then the highest quality, then by name,
         * so the same phone always picks the same voice.
         */
        fun pickVoice(tts: TextToSpeech): Voice? = tts.voices.orEmpty()
            .filter { v ->
                v.locale.language == Locale.ENGLISH.language && !v.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()
            }
            .sortedWith(
                compareByDescending<Voice> { it.locale.country == Locale.US.country }
                    .thenByDescending { it.quality }
                    .thenBy { it.name },
            )
            .firstOrNull()
    }
}

/**
 * One system engine and voice, used from one thread (A4 §3). [synthesize] writes the engine's file
 * beside [out], reads it back, resamples it to 24 kHz mono and writes [out] with its final sizes.
 */
class SystemVoiceSynthesizer internal constructor(
    private val tts: TextToSpeech,
    override val engineId: EngineId,
    override val modelFingerprint: String,
) : Synthesizer {
    private val done = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    init {
        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit

                override fun onDone(utteranceId: String) {
                    done.remove(utteranceId)?.complete(true)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String) {
                    done.remove(utteranceId)?.complete(false)
                }

                override fun onError(utteranceId: String, errorCode: Int) {
                    done.remove(utteranceId)?.complete(false)
                }

                // Audit PB-11: an utterance the engine stopped ends too.
                override fun onStop(utteranceId: String, interrupted: Boolean) {
                    done.remove(utteranceId)?.complete(false)
                }
            },
        )
    }

    override suspend fun warmUp() = Unit

    /**
     * The 1.0 band only (§6.1). Engines apply a requested rate their own way: the API 28 image's
     * Google TTS (210315196) turns 1.5x into 1.14x and 2x into 1.33x, so a faster band could never
     * be trusted to be what it says (decision log, 5 Dec 2026).
     */
    override val renderBands: List<Float> get() = V1_RENDER_BANDS

    override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult =
        if (renderBand in renderBands) render(text, out) else SynthResult.Failed(SynthFailure.REJECTED)

    /** The engine writes its own file beside [out]; it is converted to 24 kHz mono, then removed. */
    private suspend fun render(text: String, out: File): SynthResult {
        val raw = File(out.parentFile, out.name + RAW)
        val id = UUID.randomUUID().toString()
        val finished = CompletableDeferred<Boolean>().also { done[id] = it }
        tts.setSpeechRate(NORMAL_RATE)
        val queued = tts.synthesizeToFile(text, Bundle(), raw, id) == TextToSpeech.SUCCESS
        if (!queued) done.remove(id)
        return try {
            when {
                !queued -> SynthResult.Failed(SynthFailure.REJECTED)
                !finished.awaitCancellable(timeoutMs(text)) -> SynthResult.Failed(SynthFailure.CRASHED)
                else -> withContext(Dispatchers.IO) { convert(raw, out) }
            }
        } finally {
            done.remove(id) // a cancelled or timed-out call leaves no entry behind (audit PB-11)
            raw.delete()
        }
    }

    /**
     * True when the engine finished. A service that died answers nothing, so the wait has a limit
     * (audit PB-11): then the call is a crash, and the ladder steps down as for any crash (§11.4).
     */
    private suspend fun CompletableDeferred<Boolean>.awaitCancellable(timeoutMs: Long): Boolean = try {
        withTimeoutOrNull(timeoutMs) { await() } ?: false.also { tts.stop() }
    } catch (e: kotlinx.coroutines.CancellationException) {
        tts.stop()
        throw e
    }

    /** [A, new] Generous: a sentence's audio is a few seconds and engines make it faster than it plays. */
    private fun timeoutMs(text: String) = MIN_WAIT_MS + text.length * WAIT_MS_PER_CHAR

    @Suppress("SwallowedException") // An unreadable engine file is a failed call; nothing about it is logged.
    private fun convert(raw: File, out: File): SynthResult = try {
        val pcm = Resampler.toOutputFormat(WavReader.read(raw))
        WavWriter.write(out, pcm)
        SynthResult.Ok(pcm.durationUs / MICROS_PER_MILLI)
    } catch (e: IOException) {
        SynthResult.Failed(SynthFailure.CRASHED)
    }

    override fun close() {
        done.values.forEach { it.complete(false) } // nothing waits on a shut engine (audit PB-11)
        done.clear()
        tts.shutdown()
    }

    private companion object {
        const val RAW = ".raw.tmp" // ends in .tmp, so a leftover after a crash is swept with the app's other temp files
        const val NORMAL_RATE = 1.0f
        const val MICROS_PER_MILLI = 1_000L
        const val MIN_WAIT_MS = 30_000L
        const val WAIT_MS_PER_CHAR = 100L
    }
}
