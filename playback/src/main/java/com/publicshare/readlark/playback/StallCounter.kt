// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * F04 (U20): the third stall within 10 minutes raises the one-tap offer of a faster voice, once,
 * until the listener answers it. The voice never changes here: only the listener's tap on the offer
 * can change it (§11.5). A stall is a wait of at least [MIN_STALL_MS] while meant to play, at a
 * sentence boundary; the wait after a load or a seek is not one.
 */
class StallCounter(private val now: () -> Long) {
    private val stalls = ArrayDeque<Long>()
    private var offered = false

    /** A stall of [durationMs] ended. True when the offer should show now. */
    fun stalled(durationMs: Long): Boolean {
        if (durationMs < MIN_STALL_MS) return false
        val at = now()
        stalls.addLast(at)
        while (stalls.isNotEmpty() && at - stalls.first() > WINDOW_MS) stalls.removeFirst()
        val offer = !offered && stalls.size >= STALLS
        if (offer) offered = true
        return offer
    }

    /** The listener answered the offer (Switch or Not now): counting starts again. */
    fun answered() {
        stalls.clear()
        offered = false
    }

    companion object {
        /** F04: the 3rd stall... */
        const val STALLS = 3

        /** ...within 10 minutes. */
        const val WINDOW_MS = 10 * 60_000L

        /** [A, new] Shorter waits are not stalls (PL6 shows nothing under 1 s either). */
        const val MIN_STALL_MS = 1_000L
    }
}
