// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** §4.2: anchors point at the PDF's own text, across lines, pages, expansions and deletions. */
class AnchorTest {
    @Test fun everyAnchorCoversItsUnitsSourceWords() {
        Corpus.documents.forEach { (name, pages) ->
            val sources = pages.associate { it.index to it.lines.joinToString("\n") { l -> l.text } }
            TextPipeline().process(pages).units.forEach { unit ->
                val source = unit.anchors.joinToString(" ") {
                    sources.getValue(it.page).substring(it.charStart, it.charEnd)
                }
                val firstWord = unit.text.takeWhile { it.isLetter() }.lowercase(java.util.Locale.ROOT)
                if (firstWord.length > 2 && firstWord !in EXPANDED) {
                    assert(source.lowercase(java.util.Locale.ROOT).contains(firstWord)) {
                        "$name: '${unit.text}' vs '$source'"
                    }
                }
            }
        }
    }

    @Test fun anExpansionAnchorsToWhatItReplaced() {
        val unit = TextPipeline().processPaste("It cost $5 today.").units.single()
        assertEquals(listOf(Anchor(0, 0, 17)), unit.anchors)
    }

    @Test fun aUnitAcrossAPageBreakHasOneAnchorPerPage() {
        val pages = listOf(
            page(0) { block("The sentence starts on one page and", indent = false) },
            page(1) { block("ends on the next.", indent = false) },
        )
        val unit = TextPipeline().process(pages).units.single()
        assertEquals(listOf(Anchor(0, 0, 35), Anchor(1, 0, 17)), unit.anchors)
    }

    @Test fun pastedTextAnchorsToTheRawString() {
        val text = "First line\nsecond line.\n\nNew paragraph."
        val units = TextPipeline().processPaste(text).units
        assertEquals("First line second line.", units[0].text)
        assertEquals(listOf(Anchor(0, 0, 23)), units[0].anchors)
        assertEquals(listOf(Anchor(0, 25, 39)), units[1].anchors)
    }

    private companion object {
        /** First words that are our expansions, not the page's words. */
        val EXPANDED = setOf("doctor", "mister", "professor", "figure", "nineteen", "twenty", "one", "two", "three")
    }
}
