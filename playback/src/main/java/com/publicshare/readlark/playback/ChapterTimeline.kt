// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * The book-level timeline media surfaces see (ARCHITECTURE §9): one item per chapter (a 10-page
 * part until outlines arrive, §4.3), with the position and duration in 1x content time.
 *
 * I4: the reported position only moves backwards on a user seek. A unit's place in its chapter is
 * fixed when the playhead reaches it: on a natural advance, the previous unit's real length is
 * added; on a seek, it is the sum of the lengths before it, real where known and estimated where
 * not. Estimates only ever change lengths after the playhead. The duration is the place of the
 * current unit plus the lengths from it to the chapter's end, published at most every
 * [PUBLISH_EVERY_MS] and only on a change over [PUBLISH_CHANGE] (or at once after a seek or a new
 * chapter).
 */
class ChapterTimeline(
    private val units: BookUnits,
    realUs: (Int) -> Long?,
    private val now: () -> Long,
) {
    private val lengths = LengthEstimator(units, realUs)

    private val lengthUs: (Int) -> Long = { i -> lengths.lengthUs(i, unit) }

    /** The unit the playhead is on, and where it starts in its chapter. */
    var unit: Int = 0
        private set
    private var baseUs = 0L

    /** The furthest the player has reported inside the current unit. */
    private var playedUs = 0L
    private var publishedUs = 0L
    private var publishedAt = Long.MIN_VALUE / 2

    /** The chapter (part) the playhead is in. */
    val chapter: Int get() = chapterOf(unit)

    val chapterCount: Int get() = units.lastPart + 1

    fun chapterOf(unit: Int): Int = if (unit < units.size) BookUnits.partOf(units[unit].page) else units.nextPart

    /** The playhead moved to [to]: by itself (the next unit), or by a user's seek. */
    fun moveTo(to: Int, bySeek: Boolean) {
        val from = unit
        baseUs = when {
            bySeek || chapterOf(to) != chapterOf(from) || to != from + 1 -> offsetUs(to)
            // What actually played, if the player ran a little past the recorded length (I4).
            else -> baseUs + maxOf(lengthUs(from), playedUs)
        }
        playedUs = 0L
        unit = to
        if (bySeek || chapterOf(to) != chapterOf(from)) publishedAt = Long.MIN_VALUE / 2
    }

    /**
     * Position in the chapter, from the position inside the current unit. Not held at the unit's
     * recorded length: the player can run a little past it at a boundary, and holding it there made
     * the next unit's start look like a step back (found on the device, P4-09).
     */
    fun positionUs(inUnitUs: Long): Long {
        playedUs = maxOf(playedUs, inUnitUs.coerceAtLeast(0L))
        return baseUs + playedUs
    }

    /** The chapter's duration as published (see the class comment). */
    fun durationUs(): Long {
        val fresh = maxOf(baseUs + remainingUs(), baseUs + maxOf(lengthUs(unit), playedUs))
        val due = now() - publishedAt >= PUBLISH_EVERY_MS
        val changed = publishedUs == 0L || kotlin.math.abs(fresh - publishedUs) > publishedUs * PUBLISH_CHANGE
        if (due && changed) {
            publishedUs = fresh
            publishedAt = now()
        }
        return maxOf(publishedUs, baseUs + maxOf(lengthUs(unit), playedUs))
    }

    /** The estimated duration of a whole loaded chapter, or null if it is not loaded. */
    fun chapterDurationUs(chapter: Int): Long? = range(chapter)?.sumOf { lengthUs(it) }

    /**
     * The unit holding [positionUs] of [chapter] (§9: a 30 s seek snaps to the start of the unit it
     * lands in). Before the chapter's start, the previous chapter's units if loaded, else its first
     * unit; past its end, the next chapter's first unit.
     */
    fun unitAt(chapter: Int, positionUs: Long): Int {
        val range = range(chapter)
        val before = if (positionUs < 0) chapterDurationUs(chapter - 1) else null
        return when {
            range == null -> unit
            positionUs >= 0 -> within(range, positionUs)
            before == null -> range.first
            else -> unitAt(chapter - 1, before + positionUs)
        }
    }

    private fun within(range: IntRange, positionUs: Long): Int {
        var end = 0L
        for (i in range) {
            end += lengthUs(i)
            if (positionUs < end) return i
        }
        return minOf(range.last + 1, units.size) // past the end: the next chapter (or its placeholder)
    }

    private fun offsetUs(to: Int): Long =
        range(chapterOf(to))?.takeWhile { it < to }?.sumOf { lengthUs(it) } ?: 0L

    private fun remainingUs(): Long = range(chapter)?.filter { it >= unit }?.sumOf { lengthUs(it) } ?: 0L

    /** The loaded units of [chapter], or null if it is not loaded. */
    private fun range(chapter: Int): IntRange? {
        val first = units.firstOf(chapter)?.takeIf { it != BookUnits.END } ?: return null
        val end = (chapter + 1..units.loadedThrough)
            .firstNotNullOfOrNull { units.firstOf(it)?.takeIf { s -> s != BookUnits.END } }
            ?: units.size
        return first until end
    }

    companion object {
        /** §9: publish duration changes at most this often... */
        const val PUBLISH_EVERY_MS = 10_000L

        /** ...and only when they change by more than this share. */
        const val PUBLISH_CHANGE = 0.02


    }
}
