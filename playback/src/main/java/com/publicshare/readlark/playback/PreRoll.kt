// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * Wait once, then play a stretch with no gaps (owner, 9 Dec 2026). A voice slower than real time
 * (R < C) stalled after every sentence, because each takes longer to make than to play. Instead,
 * when the sentence the player needs is not made, or Play starts with too little made, playback holds
 * until [target] listening seconds are ready, enough for [stretchS] with no gap (ARCHITECTURE §5.1:
 * B = T(1 - R/C)), then plays straight through, and holds again only when it runs dry. A voice that
 * keeps up never holds. Holding keeps the player in BUFFERING with the listener's Play (I1, I5).
 * Read from the player's loader threads and the main thread.
 */
class PreRoll(private val stretchS: Double = BufferPolicy.PRE_ROLL_STRETCH_S) {
    @Volatile var holding: Boolean = false
        private set

    /** Listening seconds to have ready before playing at rate [r] and speed [c]; [leftS] caps it. */
    fun target(r: Double, c: Double, leftS: Double): Double = BufferPolicy.preRoll(r, c, leftS, stretchS)

    /**
     * The player asks for a sentence: true to make it wait. [ready] says whether that sentence is
     * made; [aheadS] is what is ready from the playhead on; [target] is [target]'s answer; [idle]
     * says the scheduler is making nothing more (target reached, heat, a full store, the book made),
     * which ends a wait at once. [playing] is the listener's Play: Play with too little made waits too.
     *
     * A wait starts only when playback has run dry: the sentence at the playhead is missing (ahead
     * below [DRY_S]). The player's loader asks for sentences early; one not made yet while audio is
     * still ready before it is made in the time that audio plays, so holding it then only stopped
     * playback with audio ready (owner's phone, 12 Dec 2026).
     */
    fun holds(ready: Boolean, aheadS: Double, target: Double, idle: Boolean = false, playing: Boolean = true): Boolean {
        if (target <= 0.0) {
            holding = false
            return false
        }
        val dry = !playing || (!ready && aheadS < DRY_S)
        if (!holding && dry) holding = true // run dry: wait once
        if (holding && (aheadS >= target || idle)) holding = false
        return holding
    }

    /** Seconds still to wait while holding: what is missing, made at [r] (nothing plays meanwhile). */
    fun waitS(aheadS: Double, r: Double, c: Double, leftS: Double): Double? {
        if (!holding || r <= 0) return null
        return ((target(r, c, leftS) - aheadS).coerceAtLeast(0.0)) * c / r
    }

    fun reset() {
        holding = false
    }

    companion object {
        /** Less than any sentence: below it, the sentence at the playhead is the one missing. */
        const val DRY_S = 0.5
    }
}
