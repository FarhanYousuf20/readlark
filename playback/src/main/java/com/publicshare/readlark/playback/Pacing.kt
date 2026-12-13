// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.Pcm
import kotlin.math.abs

/**
 * ARCHITECTURE §5.5: the engine's own leading and trailing silence is trimmed and our pauses are
 * appended, at `nominal / band` length so the player's speed scales them like speech. Part of
 * `RENDER_VERSION`: change any number here and bump it.
 */
object Pacing {
    /** [A] §5.5: the pause after a sentence at 1x. */
    const val SENTENCE_PAUSE_MS = 250

    /** [A] §5.5: the pause after a paragraph at 1x. */
    const val PARAGRAPH_PAUSE_MS = 600

    /** [A, new] Samples quieter than this (about -40 dBFS) count as the engine's silence. */
    const val SILENCE_LEVEL = 330

    /** [A, new] Kept at each trimmed edge, so a soft first or last sound is never clipped. */
    const val EDGE_MS = 20

    private const val MILLIS = 1000

    fun apply(pcm: Pcm, pauseAfter: PauseAfter, band: Float = 1f): Pcm {
        require(pcm.sampleRate == AudioFormat.SAMPLE_RATE && pcm.channels == AudioFormat.CHANNELS)
        val s = pcm.samples
        val edge = samples(EDGE_MS)
        val first = s.indexOfFirst { abs(it.toInt()) >= SILENCE_LEVEL }
        val speech = if (first < 0) {
            ShortArray(0)
        } else {
            val last = s.indexOfLast { abs(it.toInt()) >= SILENCE_LEVEL }
            s.copyOfRange(maxOf(0, first - edge), minOf(s.size, last + 1 + edge))
        }
        val pauseMs = if (pauseAfter == PauseAfter.PARAGRAPH) PARAGRAPH_PAUSE_MS else SENTENCE_PAUSE_MS
        return Pcm(pcm.sampleRate, 1, speech + ShortArray(samples((pauseMs / band).toInt())))
    }

    private fun samples(ms: Int) = AudioFormat.SAMPLE_RATE * ms / MILLIS
}
