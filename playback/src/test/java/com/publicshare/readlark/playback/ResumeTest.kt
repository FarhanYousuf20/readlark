// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.text.PauseAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** U17: resume lands at the start of the saved sentence; after a text-rules change, within one sentence. */
class ResumeTest {
    private fun unitAt(page: Int, char: Int) =
        PlayUnit("x", PauseAfter.SENTENCE, 1, SegmentKey("k$page-$char"), page, char, 0)

    private val book = BookUnits(0, 1).apply {
        append(0, listOf(unitAt(3, 0), unitAt(3, 40), unitAt(3, 95), unitAt(4, 0), unitAt(4, 52)))
    }

    @Test fun table() {
        val cases = listOf(
            SavedPlace(3, 40, PIPELINE_VERSION) to 1, // the exact start of a sentence
            SavedPlace(4, 52, PIPELINE_VERSION) to 4, // the last sentence
            SavedPlace(3, 60, PIPELINE_VERSION - 1) to 1, // inside a sentence (rules changed): that sentence
            SavedPlace(3, 999, PIPELINE_VERSION - 1) to 2, // past a page's last start: that page's last sentence
            SavedPlace(2, 10, PIPELINE_VERSION) to 0, // before everything loaded: the first
            SavedPlace(9, 0, PIPELINE_VERSION) to 4, // after everything loaded: the last
        )
        cases.forEach { (place, expected) -> assertEquals("$place", expected, Resume.unitFor(book, place)) }
        assertEquals(0, Resume.unitFor(book, null))
    }

    /**
     * A text-rules update can cut the same text into more units (a sentence split at its clauses) or
     * fewer (two merged). Either way the saved start lands in the unit that holds it.
     */
    @Test fun afterARulesChangeResumeIsWithinOneSentence() {
        val saved = (0 until 30).map { unitAt(page = it / 10, char = it % 10 * 60) }
        fun cut(step: Int) = BookUnits(0, 2).apply {
            (0..2).forEach { page -> append(page, (0 until 600 step step).map { unitAt(page, it) }) }
        }
        listOf(cut(30), cut(120), cut(90)).forEach { after ->
            saved.forEach { unit ->
                val i = Resume.unitFor(after, Resume.placeOf(unit, PIPELINE_VERSION - 1))
                val sameNextPage = i + 1 < after.size && after[i + 1].page == unit.page
                val next = if (sameNextPage) after[i + 1].charStart else Int.MAX_VALUE
                assertEquals(unit.page, after[i].page)
                val holds = unit.charStart in after[i].charStart until next
                assertTrue("${unit.page}:${unit.charStart} in its unit", holds)
            }
        }
    }
}
