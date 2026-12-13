// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/** What the sleep timer is set to (F08). */
sealed interface TimerMode {
    data object Off : TimerMode

    /** A preset of [minutes] listening minutes (extensions add to the time left, not to this). */
    data class Duration(val minutes: Int) : TimerMode

    /** Until the end of [chapter] (0-based; the 10-page part when the book has no outline). */
    data class EndOfChapter(val chapter: Int) : TimerMode
}

/**
 * F08's sleep timer, pure (U18, U19). It counts listening time only: [listening] starts and stops
 * the count, so a pause, a call or a wait for a decision does not use it up, and it reads only the
 * monotonic [elapsedMs] (`elapsedRealtime`), so a clock or time-zone change does nothing (F08-AT04).
 * It never stops anything itself: the engine asks [stopsBefore] at each sentence boundary and
 * [dueWhileWaiting] while the player waits for audio, then fades and pauses (§9). Main thread only.
 */
class SleepTimer(private val elapsedMs: () -> Long) {
    var mode: TimerMode = TimerMode.Off
        private set

    private var leftMs = 0L
    private var countingSince: Long? = null

    /** Listening time left of a duration timer, never below 0; 0 when none runs. */
    val remainingMs: Long get() = if (mode is TimerMode.Duration) (leftMs - counted()).coerceAtLeast(0) else 0

    fun startMinutes(minutes: Int, listening: Boolean) {
        mode = TimerMode.Duration(minutes)
        leftMs = minOf(minutes * MS_PER_MINUTE, MAX_MS)
        countingSince = if (listening) elapsedMs() else null
    }

    fun startEndOfChapter(chapter: Int) {
        mode = TimerMode.EndOfChapter(chapter)
        countingSince = null
    }

    /** +5 or +15 min adds to the time left, capped at 3 h (F08-AT07). Nothing for End of chapter. */
    fun extend(minutes: Int) {
        if (mode !is TimerMode.Duration) return
        leftMs = minOf(remainingMs + minutes * MS_PER_MINUTE, MAX_MS)
        countingSince = countingSince?.let { elapsedMs() }
    }

    fun turnOff() {
        mode = TimerMode.Off
        leftMs = 0
        countingSince = null
    }

    /** Playing (not paused, not held by a call): only then does a duration timer count down. */
    fun listening(on: Boolean) {
        if (mode !is TimerMode.Duration) return
        if (on && countingSince == null) {
            countingSince = elapsedMs()
        } else if (!on && countingSince != null) {
            leftMs -= counted()
            countingSince = null
        }
    }

    /** "User seeks while End of chapter is set: the target follows the new chapter." */
    fun seekedTo(chapter: Int) {
        if (mode is TimerMode.EndOfChapter) mode = TimerMode.EndOfChapter(chapter)
    }

    /**
     * At a sentence boundary, the next sentence in [nextChapter] (null past the book's end): stop
     * before it? A duration timer stops at the first boundary at or after its deadline; End of
     * chapter after the chapter's last unit (U18, U19).
     */
    fun stopsBefore(nextChapter: Int?): Boolean = when (val m = mode) {
        TimerMode.Off -> false
        is TimerMode.Duration -> remainingMs == 0L
        is TimerMode.EndOfChapter -> nextChapter != null && nextChapter > m.chapter
    }

    /** F08 edge case: the deadline passed while no sentence plays (the F04 wait): stop at once. */
    fun dueWhileWaiting(): Boolean = mode is TimerMode.Duration && remainingMs == 0L

    private fun counted(): Long = countingSince?.let { elapsedMs() - it } ?: 0

    companion object {
        const val MS_PER_MINUTE = 60_000L

        /** F08: the most the timer can hold. */
        const val MAX_MS = 3 * 60 * MS_PER_MINUTE

        /** [A] F08 §9: the fade before the pause. */
        const val FADE_MS = 2_000L
    }
}
