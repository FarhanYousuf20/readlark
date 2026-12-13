// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.text.PauseAfter
import org.junit.Assert.assertEquals
import org.junit.Test

/** U16, the in-app half: tap = sentence, long-press = paragraph (the ±30 s half is in ChapterTimelineTest). */
class NavigationTest {
    /** Part 0: paragraphs 0 (units 0–2), 1 (3–4); part 1: paragraph 0 again (5–7), as ids restart per part. */
    private val units = BookUnits(0, 1).apply {
        fun u(i: Int, page: Int, para: Int) = PlayUnit("u$i", PauseAfter.SENTENCE, 10, SegmentKey("k$i"), page, i, para)
        append(0, listOf(u(0, 0, 0), u(1, 0, 0), u(2, 1, 0), u(3, 2, 1), u(4, 2, 1)))
        append(1, listOf(u(5, 10, 0), u(6, 10, 0), u(7, 11, 0)))
    }

    @Test fun nextParagraph() {
        val cases = mapOf(0 to 3, 1 to 3, 3 to 5, 4 to 5, 5 to 8, 7 to 8)
        cases.forEach { (from, to) -> assertEquals("from $from", to, Navigation.nextParagraph(units, from)) }
    }

    @Test fun previousParagraph() {
        val cases = mapOf(
            4 to 3, // inside a paragraph: its start
            3 to 0, // at a paragraph's start: the one before
            5 to 3, // a new part's first paragraph has the same id as part 0's first, but is not it
            6 to 5,
            0 to 0, // nothing before
        )
        cases.forEach { (from, to) -> assertEquals("from $from", to, Navigation.previousParagraph(units, from)) }
    }
}
