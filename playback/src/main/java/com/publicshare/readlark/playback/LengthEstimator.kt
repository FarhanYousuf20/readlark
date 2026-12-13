// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.text.PauseAfter

/**
 * A unit's length (ARCHITECTURE §9): real once its segment exists; otherwise estimated phonemes
 * times the seconds per phoneme learned from the units already made near the playhead, plus our
 * pause (§5.5).
 */
class LengthEstimator(
    private val units: BookUnits,
    private val realUs: (Int) -> Long?,
    private val nowNs: () -> Long = System::nanoTime,
) {
    private var learned: Pair<Long, Long>? = null // (real speech µs, phonemes) over made units

    /**
     * The last rate learned: for its playhead, for [RELEARN_NS]. The session's state sums every unit
     * of the book, and learning afresh for each unmade one was about 80 store look-ups apiece on the
     * main thread (audit PB-02).
     */
    @Volatile private var cached: Triple<Int, Long, Double>? = null // (playhead, when, µs per phoneme)

    fun lengthUs(unit: Int, playhead: Int): Long =
        if (unit >= units.size) 0L else realUs(unit) ?: estimateUs(unit, playhead)

    private fun estimateUs(unit: Int, playhead: Int): Long =
        (units[unit].estPhonemes * rateAt(playhead)).toLong() + pauseUs(units[unit])

    private fun rateAt(playhead: Int): Double {
        val now = nowNs()
        cached?.let { (at, wh, rate) -> if (at == playhead && now - wh < RELEARN_NS) return rate }
        return usPerPhoneme(playhead).also { cached = Triple(playhead, now, it) }
    }

    /** Learns from up to [LEARN_SAMPLE] made units each side of the playhead; [US_PER_PHONEME] until then. */
    private fun usPerPhoneme(playhead: Int): Double {
        var speech = 0L
        var phonemes = 0L
        for (i in maxOf(0, playhead - LEARN_SAMPLE)..minOf(units.size - 1, playhead + LEARN_SAMPLE)) {
            val real = realUs(i) ?: continue
            speech += maxOf(0L, real - pauseUs(units[i]))
            phonemes += units[i].estPhonemes
        }
        if (phonemes > 0) learned = speech to phonemes
        return learned?.let { (s, p) -> s.toDouble() / p } ?: US_PER_PHONEME
    }

    private fun pauseUs(unit: PlayUnit): Long {
        val ms = if (unit.pauseAfter == PauseAfter.PARAGRAPH) Pacing.PARAGRAPH_PAUSE_MS else Pacing.SENTENCE_PAUSE_MS
        return ms * US_PER_MS
    }

    companion object {
        /** [A, new] Speech per estimated phoneme before any unit is made: about 13 phonemes a second. */
        const val US_PER_PHONEME = 75_000.0

        private const val LEARN_SAMPLE = 40
        private const val RELEARN_NS = 1_000_000_000L
        private const val US_PER_MS = 1_000L
    }
}
