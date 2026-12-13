// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import java.util.concurrent.ConcurrentHashMap

/**
 * The units playback knows for one book, loaded in 10-page parts from [startPart] on (ARCHITECTURE
 * §4.3, owner 5 Dec 2026). It only grows, one whole part at a time, so an index never changes
 * meaning while the book is loaded. Read from any thread; [append] and [rekey] from one. The units are
 * an immutable list swapped whole, so a reader on the player's loader threads sees either the list
 * before a change or after it, and a voice change re-keys a long book in one O(n) step (crash and ANR
 * audit, 9 Dec 2026: per-element copy-on-write made it O(n²) on the main thread).
 */
class BookUnits(val startPart: Int, val lastPart: Int) {
    @Volatile private var list: List<PlayUnit> = emptyList()
    private val partStarts = ConcurrentHashMap<Int, Int>()

    @Volatile var loadedThrough: Int = startPart - 1
        private set

    val size: Int get() = list.size

    operator fun get(index: Int): PlayUnit = list[index]

    /** Every part to the end of the book is loaded. */
    val complete: Boolean get() = loadedThrough >= lastPart

    /** The next part to load. */
    val nextPart: Int get() = loadedThrough + 1

    fun append(part: Int, units: List<PlayUnit>) {
        require(part == nextPart && part <= lastPart) { "parts load in order" }
        partStarts[part] = list.size
        list = list + units
        loadedThrough = part
    }

    /**
     * The index of [part]'s first unit, if it is known: a part with no units (scanned pages) starts
     * where the next non-empty part does, so this waits for that one. [END] past the last unit.
     */
    fun firstOf(part: Int): Int? {
        val start = partStarts[part] ?: return null
        return when {
            start < list.size -> start
            complete -> END
            else -> null
        }
    }

    fun indexOf(predicate: (PlayUnit) -> Boolean): Int = list.indexOfFirst(predicate)

    /** The units now, as one consistent list (to prepare a re-key off the main thread). */
    fun snapshot(): List<PlayUnit> = list

    /**
     * A new voice (§11.5): every unit is given [rekey]'s result, and the new list replaces the old in
     * one step. Indexes keep their meaning (the same sentence); only the segment a unit plays may
     * change. Main thread, like [append].
     */
    fun rekey(rekey: (index: Int, unit: PlayUnit) -> PlayUnit) {
        val now = list
        list = List(now.size) { i -> rekey(i, now[i]) }
    }

    companion object {
        /** [ARCHITECTURE §4.3] Pages per part. */
        const val PART_PAGES = 10

        /** A part that turned out to hold nothing before the end of the book. */
        const val END = -1

        fun partOf(page: Int): Int = page / PART_PAGES

        fun lastPart(pageCount: Int): Int = partOf(maxOf(0, pageCount - 1))

        /** The pages of [part], 1-based, for its label ("Pages 1–10"). */
        fun pagesOf(part: Int, pageCount: Int): IntRange {
            val first = part * PART_PAGES
            return (first + 1)..minOf(pageCount, first + PART_PAGES)
        }
    }
}
