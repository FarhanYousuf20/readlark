// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * F03 in-app navigation (U16): tap = previous/next sentence, long-press = previous/next paragraph.
 * Paragraph ids count within a part, so a paragraph is (part, paragraphId).
 */
/** The in-app moves (F03): tap and long-press on previous and next. */
enum class Move { PREVIOUS_SENTENCE, NEXT_SENTENCE, PREVIOUS_PARAGRAPH, NEXT_PARAGRAPH }

object Navigation {
    /** F03: Previous within the first 2 s of a sentence goes to the sentence before. */
    const val RESTART_WITHIN_MS = 2_000L

    /** Before the first loaded unit: the caller reloads from the end of the part before (§4.3). */
    const val BEFORE_LOADED = -1

    /**
     * Where [move] goes from [current], [positionMs] into it. Null when there is nowhere to go (next
     * at the end of the book).
     */
    fun target(move: Move, units: BookUnits, current: Int, positionMs: Long): Int? = when (move) {
        Move.NEXT_SENTENCE -> (current + 1).takeIf { it < units.size || !units.complete }
        Move.NEXT_PARAGRAPH -> nextParagraph(units, current).takeIf { it < units.size || !units.complete }
        Move.PREVIOUS_PARAGRAPH -> previousParagraph(units, current)
        Move.PREVIOUS_SENTENCE -> {
            val back = if (positionMs > RESTART_WITHIN_MS) current else current - 1
            when {
                back >= 0 -> back
                units.startPart > 0 -> BEFORE_LOADED
                else -> 0
            }
        }
    }

    private fun paragraph(units: BookUnits, i: Int) = BookUnits.partOf(units[i].page) to units[i].paragraphId

    /** The first unit of the paragraph after [current]'s; [BookUnits.size] if that is not loaded yet. */
    fun nextParagraph(units: BookUnits, current: Int): Int {
        if (current >= units.size) return current
        val here = paragraph(units, current)
        return (current + 1 until units.size).firstOrNull { paragraph(units, it) != here } ?: units.size
    }

    /**
     * The start of [current]'s paragraph; from a paragraph's first unit, the start of the one before.
     * Never before the first loaded unit.
     */
    fun previousParagraph(units: BookUnits, current: Int): Int {
        if (units.size == 0) return 0
        val at = current.coerceAtMost(units.size - 1)
        val start = startOf(units, at)
        return if (start < at || start == 0) start else startOf(units, start - 1)
    }

    private fun startOf(units: BookUnits, i: Int): Int {
        val here = paragraph(units, i)
        var s = i
        while (s > 0 && paragraph(units, s - 1) == here) s--
        return s
    }
}
