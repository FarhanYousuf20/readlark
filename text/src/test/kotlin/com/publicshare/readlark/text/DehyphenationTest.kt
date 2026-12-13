// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** U02 and F06-AT04: a broken word joins only if the joined form is a word in the bundled list. */
class DehyphenationTest {
    private fun join(vararg lines: String): String = TextPipeline().processPaste(lines.joinToString("\n")).units
        .joinToString(" ") { it.text }

    @ParameterizedTest(name = "{0} + {1} = {2}")
    @CsvSource(
        "infor-, mation, information",
        "self-, aware, self-aware",
        "comput-, ers, computers",
        "run-, ning, running",
        "beauti-, ful, beautiful",
        "well-, known, well-known",
        "Anglo-, Saxon, Anglo-Saxon",
        "care-, fully, carefully",
        "INTER-, NATIONAL, INTERNATIONAL", // all caps (owner 13 Dec 2026, audit TX-20)
        "SELF-, AWARE, SELF-AWARE",
    )
    fun joinsOnlyRealWords(first: String, second: String, expected: String) {
        assertEquals("The $expected thing.", join("The $first", "$second thing."))
    }

    @Test fun aPageWithNothingToReadEndsTheParagraph() {
        // Owner 13 Dec 2026, audit TX-20: the words after a blank page are not joined to those before it.
        val book = listOf(
            page(0) { paragraph("The first page stops in the middle of a", indent = false) },
            page(1) {},
            page(2) { paragraph("thought that the third page carries on.", indent = false) },
        )
        val units = TextPipeline().process(book).units
        assertTrue(units.first().paragraphId != units.last().paragraphId, units.joinToString(" / ") { it.text })
    }

    @Test fun aSoftHyphenAlwaysJoins() {
        assertEquals("The zorbleflax thing.", join("The zorble­", "flax thing."))
    }

    @Test fun theBundledListIsTheFullWeb2Subset() {
        val words = WordList.bundled
        assertTrue(words.size > 200_000, "size ${words.size}")
        assertTrue(words.contains("information"))
        assertTrue(!words.contains("selfaware"))
    }
}
