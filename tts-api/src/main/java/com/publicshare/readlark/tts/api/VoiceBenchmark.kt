// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import java.io.File

/**
 * The voice benchmark (ARCHITECTURE §11.3, F05): R_cool for each render band, measured as rendered
 * audio seconds over wall seconds across short sentences. It never starts a call that would not
 * finish by its deadline at the pace seen so far, so a run keeps to its time (F05-AT06: 15 s in all).
 * The sentences are the app's own, never a book's (A6).
 */
class VoiceBenchmark(
    /** Monotonic time in milliseconds (`SystemClock.elapsedRealtime` in the app). */
    private val clockMs: () -> Long,
    private val sentences: List<String> = SENTENCES,
) {
    /**
     * Measures [synth] at each band in [bandsTenths] until [deadlineMs] (on [clockMs]), the time shared
     * equally between the bands. Returns R per band in tenths; a band that got no whole call has no
     * entry. Null if the engine failed a call: it is not measured, and its crash is counted (§11.4).
     */
    suspend fun measure(
        synth: Synthesizer,
        bandsTenths: List<Int>,
        deadlineMs: Long,
        scratch: File,
    ): Map<Int, Double>? {
        val rates = mutableMapOf<Int, Double>()
        for ((i, band) in bandsTenths.withIndex()) {
            val left = deadlineMs - clockMs()
            val until = clockMs() + left / (bandsTenths.size - i)
            val r = when (val m = band(synth, band, until, scratch)) {
                Measured.Failed -> return null
                Measured.NoTime -> null
                is Measured.Rate -> m.r
            }
            r?.let { rates[band] = it }
        }
        return rates
    }

    private sealed interface Measured {
        data object Failed : Measured

        data object NoTime : Measured

        data class Rate(val r: Double) : Measured
    }

    private suspend fun band(synth: Synthesizer, bandTenths: Int, untilMs: Long, scratch: File): Measured {
        var audioMs = 0L
        var wallMs = 0L
        var lastCallMs = 0L
        var i = 0
        val out = File(scratch, "benchmark.wav")
        try {
            while (clockMs() + lastCallMs <= untilMs) {
                val text = sentences[i++ % sentences.size]
                val start = clockMs()
                val result = synth.synthesize(text, bandTenths / TENTHS, out)
                lastCallMs = clockMs() - start
                if (result !is SynthResult.Ok) return Measured.Failed
                audioMs += result.durationMs
                wallMs += lastCallMs
            }
        } finally {
            out.delete()
        }
        return if (wallMs > 0 && audioMs > 0) Measured.Rate(audioMs.toDouble() / wallMs) else Measured.NoTime
    }

    companion object {
        /** F05: the whole run, every engine and band, in at most 15 s. */
        const val TOTAL_MS = 15_000L

        private const val TENTHS = 10f

        /** Short, plain sentences (about two seconds each), so a slow engine still fits several calls. */
        val SENTENCES = listOf(
            "The morning train was quiet, and most people were reading.",
            "She turned the page and kept listening to the story.",
            "Rain had fallen all night, so the streets were bright and clean.",
            "He said the meeting would start a little after nine.",
            "A small boat crossed the harbour as the sun came up.",
            "Nobody expected the old bridge to be finished so soon.",
            "They walked home slowly, talking about the long week.",
            "The library opens at ten and closes early on Sundays.",
        )
    }
}
