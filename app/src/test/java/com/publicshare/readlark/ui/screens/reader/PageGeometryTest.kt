// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.text.Anchor
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.TextLine
import com.publicshare.readlark.text.TextPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** F07 page view (P4-10b): a sentence's anchors become boxes on its lines; a tap finds its sentence. */
class PageGeometryTest {
    private val page = PageText(
        3,
        600f,
        800f,
        listOf(
            TextLine("The engine hummed all winter. Ada", PdfRect(60f, 100f, 400f, 112f)),
            TextLine("climbed the ridge on the third day.", PdfRect(60f, 120f, 410f, 132f)),
        ),
    )

    @Test fun aSentenceOverTwoLinesIsTwoBoxes() {
        // "Ada climbed the ridge on the third day." starts at 30 and ends at the end of line 2 (34 + 1 + 35).
        val rects = PageGeometry.highlight(page, listOf(Anchor(3, 30, 70), Anchor(9, 0, 5)))
        assertEquals("one box per line; the other page's anchor is not drawn here", 2, rects.size)
        assertEquals(100f / 800f, rects[0].top, 1e-4f)
        assertEquals(400f / 600f, rects[0].right, 1e-4f) // to the end of line 1
        assertEquals(60f / 600f, rects[1].left, 1e-4f) // from the start of line 2
        assertTrue(rects[0].left > 60f / 600f) // "Ada" starts partway along line 1
    }

    @Test fun aTapFindsTheCharacterAndBlankPaperFindsNothing() {
        val start = PageGeometry.charAt(page, 62f / 600f, 106f / 800f)
        assertEquals(0, start)
        val secondLine = PageGeometry.charAt(page, 70f / 600f, 126f / 800f)
        assertTrue(secondLine!! >= 35) // past line 1 and its "\n"
        assertNull(PageGeometry.charAt(page, 0.5f, 0.9f))
    }

    /** The anchors the pipeline gives index the same text the page's lines make (PageCodec). */
    @Test fun pipelineAnchorsLandOnTheirLines() {
        val units = TextPipeline().process(listOf(page.copy(index = 0)), 1).units
        val text = page.lines.joinToString("\n") { it.text }
        units.forEach { unit ->
            unit.anchors.forEach { a ->
                val covered = text.substring(a.charStart, a.charEnd)
                assertTrue("anchor over real text: '$covered'", covered.isNotBlank())
            }
            assertTrue(PageGeometry.highlight(page.copy(index = 0), unit.anchors).isNotEmpty())
        }
    }
}
