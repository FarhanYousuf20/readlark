// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/** What the scheduler should do about the buffer ahead of the playhead (ARCHITECTURE §5.4). */
enum class BufferAction { URGENT, FILL, IDLE, KEEP }

/**
 * §5.4's policy. "Ahead" is ready audio after the playhead in listening seconds (rendered seconds
 * divided by the playback speed). Bursts between [target] and `target - HYSTERESIS` keep heat
 * down. All numbers are [A] until E1 and E3; the thermal ladder (§12, P4-12) caps the target.
 */
object BufferPolicy {
    /** [A] Below this, synthesize urgently and pause other background work. */
    const val LOW_WATERMARK_S = 20.0

    /** [A] The least the buffer aims for. */
    const val MIN_TARGET_S = 90.0

    /** [A] Fill again once the buffer falls this far below its target. */
    const val HYSTERESIS_S = 30.0

    /** [A] Margin over the predicted deficit. */
    const val DEFICIT_MARGIN_S = 30.0

    /**
     * [A, new] Owner, 13 Dec 2026: the most audio kept ready, playing or paused, unless charging. A slow
     * voice's deficit for a long book was about an hour ahead, which kept the GPU busy while paused.
     */
    const val MAX_READY_S = 600.0

    /** Owner, 9 Dec 2026: a voice slower than real time waits once for this much listening with no gap. */
    const val PRE_ROLL_STRETCH_S = 300.0

    /**
     * Listening seconds to have ready so [stretchS] plays with no gap at rate [r] and speed [c]
     * (§5.1: B = T(1 - R/C)), capped by the [leftS] listening seconds left; 0 if R >= C.
     */
    fun preRoll(r: Double, c: Double, leftS: Double, stretchS: Double = PRE_ROLL_STRETCH_S): Double =
        if (r <= 0 || r >= c) 0.0 else minOf(stretchS * (1 - r / c), leftS)

    /**
     * §5.1: listening seconds that must be ready before starting so that generation at [r] never
     * falls behind consumption at [c] over [remainingAudioS] of rendered audio; 0 if R >= C.
     */
    fun deficit(remainingAudioS: Double, r: Double, c: Double): Double =
        if (r >= c || r <= 0) 0.0 else remainingAudioS * (1 - r / c) / c

    /**
     * The listening seconds to aim for: the whole chapter while charging and cool (§5.4), only the
     * low watermark when SEVERE, nothing when synthesis is stopped (§12). Normally at least the
     * pre-roll, so a slow voice's one wait is for the whole stretch, and at most [MAX_READY_S].
     */
    fun target(remainingAudioS: Double, r: Double, c: Double, synthesis: Synthesis): Double = when (synthesis) {
        Synthesis.CHAPTER -> Double.MAX_VALUE
        Synthesis.NORMAL -> minOf(
            MAX_READY_S,
            maxOf(MIN_TARGET_S, deficit(remainingAudioS, r, c) + DEFICIT_MARGIN_S, preRoll(r, c, remainingAudioS / c)),
        )
        Synthesis.LOW_WATERMARK_ONLY -> LOW_WATERMARK_S
        Synthesis.STOP -> 0.0
    }

    fun action(aheadS: Double, targetS: Double): BufferAction = when {
        aheadS < LOW_WATERMARK_S -> BufferAction.URGENT
        aheadS < targetS - HYSTERESIS_S -> BufferAction.FILL
        aheadS >= targetS -> BufferAction.IDLE
        else -> BufferAction.KEEP
    }
}

/**
 * ARCHITECTURE §7: the player's playlist is always the current unit and the next [AHEAD], ready or
 * not, so it can never run out of items before the document does (I1).
 */
object PlaylistWindow {
    /** [A] §7: units held in the playlist after the current one. */
    const val AHEAD = 8

    fun range(current: Int, count: Int): IntRange = current..minOf(count - 1, current + AHEAD)
}
