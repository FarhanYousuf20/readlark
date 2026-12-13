// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.mediapipe

import android.os.Build
import android.os.Process
import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.Synthesizer
import java.io.File

/** Which natural voice, and how it runs (ARCHITECTURE §11.1). */
enum class NaturalEngine(
    val id: String,
    val voice: String,
    internal val gpu: Boolean,
    internal val voiceId: String?,
    /**
     * What this engine's audio is made with, beyond the model file: part of its fingerprint, so audio
     * cached under an older way of making it is made again. "ocl1": Kokoro's vocoder on the GPU through
     * OpenCL (9 Dec 2026). Before the manifest declared OpenCL, "GPU" Kokoro silently ran on the CPU,
     * whose audio has an audible echo; those cached sentences must never play again. "ocl2": the same
     * with target bucket 0 (10 Dec 2026), so audio and the voice test are made afresh.
     */
    internal val render: String = "",
) {
    KOKORO_GPU("kokoro-gpu", "kokoro", gpu = true, voiceId = KOKORO_VOICE, render = "ocl2"),
    PHONON_CPU("phonon-cpu", "phonon", gpu = false, voiceId = null), // the model's one voice
}

/** The model's SHA-256 plus how [engine] makes audio from it: the voice's fingerprint (§8.3 keys). */
internal fun fingerprintOf(engine: NaturalEngine, sha256: String): String =
    if (engine.render.isEmpty()) sha256 else "$sha256+${engine.render}"

/** Kokoro's voice: the one the MediaPipe sample and the P0-11 spike use. */
const val KOKORO_VOICE = "af_heart"

/** An installed model file and what pins it. */
class InstalledModel(val file: File, val sha256: String, val cacheDir: File)

/**
 * One natural-voice rung of the ladder. [isAvailable] never touches MediaPipe: its classes and
 * native code are loaded only by [create], and only in a 64-bit arm64 process (§11.2), so a 32-bit
 * phone never class-loads them.
 */
class MediaPipeProvider(
    private val engine: NaturalEngine,
    /** §11.2's gate for this rung (64-bit, RAM; Kokoro on the CPU needs more). */
    private val allowed: () -> Boolean,
    /** The model, if installed whole and verified. */
    private val model: () -> InstalledModel?,
    /** The app's version, so an update gives a stepped-down engine another chance (§11.4). */
    private val appVersion: String,
    /** MediaPipe's `targetBucket` instead of the built-in one, when set (a debug measurement only). */
    private val bucket: () -> Int? = { null },
) : EngineProvider {
    override val engineId = EngineId(engine.id)
    override val voice = engine.voice
    // A new render is a new version too, so the voice is measured again for it (F05: after a model change).
    override val version: String get() = "$appVersion/${fingerprint.orEmpty()}"
    override val fingerprint: String? get() = model()?.sha256?.let { fingerprintOf(engine, it) }

    override suspend fun isAvailable(): Boolean = arm64() && allowed() && model() != null

    override suspend fun create(): Synthesizer {
        check(arm64()) { "natural voices are arm64-v8a only" }
        val installed = checkNotNull(model()) { "model not installed" }
        val voice = MediaPipeVoice.open(engine, installed, bucket())
        // A warm-up that fails, or whose caller gives up, must not leave a 300 MB engine behind.
        @Suppress("TooGenericExceptionCaught") // rethrown after closing
        try {
            voice.warmUp()
        } catch (e: Throwable) {
            voice.close()
            throw e
        }
        return voice
    }

    companion object {
        /** MediaPipe ships `arm64-v8a` code only in this app (§11.2); a 64-bit process on it is required. */
        fun arm64(): Boolean = Process.is64Bit() && Build.SUPPORTED_64_BIT_ABIS.firstOrNull() == ARM64

        private const val ARM64 = "arm64-v8a"
    }
}
