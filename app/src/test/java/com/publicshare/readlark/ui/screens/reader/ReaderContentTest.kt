// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.TextLine
import com.publicshare.readlark.text.TextPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F07-AT03 (P4-10a): the text view shows exactly the spoken units: the same words, in the same
 * order, none added or lost, for a part with paragraphs, a paragraph running over a page break and
 * a scanned page, which becomes a divider. Every sentence's id leads back to where it starts.
 */
class ReaderContentTest {
    private fun page(index: Int, vararg paragraphs: List<String>): PageText {
        val lines = mutableListOf<TextLine>()
        var top = 100f
        paragraphs.forEach { paragraph ->
            paragraph.forEachIndexed { i, text ->
                val left = if (i == 0) 96f else 72f
                lines += TextLine(text, PdfRect(left, top, 540f, top + 12f), 12f)
                top += 15.6f
            }
            top += 12f
        }
        return PageText(index, 612f, 792f, lines)
    }

    private val pages = listOf(
        page(
            0,
            listOf("The engine hummed under the town all winter. Nobody knew where it was.", "Ada thought it was"),
            listOf("Dr. Hale said nothing at all. He kept the 12 notes in a drawer marked 1890."),
        ),
        PageText(1, 612f, 792f, emptyList(), PageStatus.SCANNED),
        page(2, listOf("listening to them, though no one else agreed. The frost lay flat as if combed.")),
    )

    @Test fun theTextViewShowsExactlyTheSpokenUnits() {
        val text = TextPipeline().process(pages, pages.size)
        val content = ReaderContent.of(0, text)
        val shown = content.blocks.flatMap { (it as? ReaderBlock.Paragraph)?.sentences.orEmpty() }.map { it.text }
        assertEquals("same words, same order", text.units.map { it.text }, shown)
        assertTrue("the scanned page is a divider", content.blocks.any { it == ReaderBlock.ScanDivider(2) })
        text.units.forEachIndexed { i, unit ->
            val place = content.places.getValue(i)
            assertEquals(unit.anchors.first().page, place.page)
            assertEquals(unit.anchors.first().charStart, place.charStart)
            assertEquals("the place leads back to its sentence", i, content.idAt(place))
        }
    }

    @Test fun partsJoinInBookOrderWithStableIds() {
        val text = TextPipeline().process(pages, pages.size)
        val second = ReaderContent.of(1, text)
        val joined = ReaderContent.join(mapOf(1 to second, 0 to ReaderContent.of(0, text)))
        val ids = joined.blocks.flatMap { (it as? ReaderBlock.Paragraph)?.sentences.orEmpty() }.map { it.id }
        assertEquals(ids.sorted(), ids)
        assertTrue(ids.first() < ReaderContent.PART_IDS && ids.last() >= ReaderContent.PART_IDS)
    }
}
