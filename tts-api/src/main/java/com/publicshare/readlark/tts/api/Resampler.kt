// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Turns any engine's PCM into 24 kHz mono (ARCHITECTURE §5.5), so a mid-chapter engine change never
 * makes the player rebuild its audio sink. Channels are averaged; the rate is changed with a
 * windowed-sinc (Lanczos) filter whose cutoff follows the lower of the two rates, so going down
 * does not alias. Pure Kotlin, deterministic (U25).
 */
object Resampler {
    /** Filter half-width in input samples at the cutoff: quality against cost. */
    private const val LOBES = 16

    fun toOutputFormat(pcm: Pcm): Pcm = resample(downmix(pcm), AudioFormat.SAMPLE_RATE)

    fun downmix(pcm: Pcm): Pcm {
        if (pcm.channels == 1) return pcm
        val mono = ShortArray(pcm.frames) { f ->
            var sum = 0
            for (c in 0 until pcm.channels) sum += pcm.samples[f * pcm.channels + c]
            (sum / pcm.channels).toShort()
        }
        return Pcm(pcm.sampleRate, 1, mono)
    }

    fun resample(mono: Pcm, rate: Int): Pcm {
        require(mono.channels == 1) { "downmix first" }
        if (mono.sampleRate == rate || mono.samples.isEmpty()) return Pcm(rate, 1, mono.samples.copyOf())
        val ratio = rate.toDouble() / mono.sampleRate
        val cutoff = minOf(1.0, ratio) // of the input Nyquist
        val half = LOBES / cutoff
        val outCount = floor(mono.samples.size * ratio).toInt()
        val input = mono.samples
        val out = ShortArray(outCount) { n ->
            val center = n / ratio
            val first = maxOf(0, (center - half).toInt() + 1)
            val last = minOf(input.size - 1, (center + half).toInt())
            var acc = 0.0
            var weights = 0.0
            for (i in first..last) {
                val x = (i - center) * cutoff
                val w = sinc(x) * sinc(x / LOBES) * cutoff
                acc += input[i] * w
                weights += w
            }
            // Dividing by the weights' sum keeps a constant signal constant, edges included.
            val value = if (abs(weights) < EPSILON) 0.0 else acc / weights
            value.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return Pcm(rate, 1, out)
    }

    private fun sinc(x: Double): Double = if (abs(x) < EPSILON) 1.0 else sin(PI * x) / (PI * x)

    private const val EPSILON = 1e-9
}
