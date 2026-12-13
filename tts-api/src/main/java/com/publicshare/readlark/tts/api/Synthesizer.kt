// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import java.io.Closeable
import java.io.File

/** An engine's stable name: `kokoro-gpu`, `phonon-cpu`, `system:<package>`. */
@JvmInline
value class EngineId(val value: String)

/** Why a synthesis call failed. Never carries the text (A6: no book text in logs or errors). */
enum class SynthFailure {
    /** The engine could not start or load its model (E-TTS-01). */
    START_FAILED,

    /** The engine died during a call (E-TTS-01; twice in a row is E-TTS-02). */
    CRASHED,

    /** The engine rejected this input, for example a unit too long for the model. */
    REJECTED,
}

sealed interface SynthResult {
    /** A complete WAV was written; [durationMs] is its audio length. */
    data class Ok(val durationMs: Long) : SynthResult

    data class Failed(val reason: SynthFailure) : SynthResult
}

/** ARCHITECTURE §6.1: v1 renders at the 1.0 band only; the player's time-stretch does every speed. */
val V1_RENDER_BANDS: List<Float> = listOf(1.0f)

/**
 * One instance per engine, used from one thread (A4 §3). [synthesize] writes a complete 24 kHz mono
 * PCM16 WAV to `out` and must honour coroutine cancellation within one unit. Its `renderBand` is the
 * speaking rate the audio is rendered at, one of [renderBands] (ARCHITECTURE §6); any other band
 * is [SynthFailure.REJECTED].
 */
interface Synthesizer : Closeable {
    val engineId: EngineId

    /** Runs on the GPU that also draws the screen, so it yields to touches (owner, 12 Dec 2026). */
    val usesGpu: Boolean get() = false

    /** The bands this engine renders at truthfully (§6.1). */
    val renderBands: List<Float> get() = V1_RENDER_BANDS

    /** The model's SHA-256, or the system engine's package and versionCode. Part of every segment key. */
    val modelFingerprint: String

    suspend fun warmUp()

    suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult
}
