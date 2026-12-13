// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** U01: abbreviations, decimals, ellipses, quotes and initials never end a sentence. */
class SentenceSplitterTest {
    private fun split(text: String) = SentenceSplitter.split(text).map { text.substring(it.first, it.last + 1) }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
        Dr. Hale arrived. She sat down.                    | Dr. Hale arrived. // She sat down.
        See Fig. 3 for details. It is clear.               | See Fig. 3 for details. // It is clear.
        Use tools, e.g. Hammers and nails. Then stop.      | Use tools, e.g. Hammers and nails. // Then stop.
        The U.S. Navy left. Then it rained.                | The U.S. Navy left. // Then it rained.
        It costs 3.50 today. Tomorrow more.                | It costs 3.50 today. // Tomorrow more.
        He waited... Then he left.                         | He waited... Then he left.
        J. R. R. Tolkien wrote it. People read it.         | J. R. R. Tolkien wrote it. // People read it.
        "Stop!" she said. He stopped.                      | "Stop!" she said. // He stopped.
        "Stop!" He stopped.                                | "Stop!" // He stopped.
        Is it? Yes! It is.                                 | Is it? // Yes! // It is.
        Apples, pears, etc. Are on sale.                   | Apples, pears, etc. Are on sale.
        The value is 2.5 and rising. Good.                 | The value is 2.5 and rising. // Good.
        It ended (finally.) Next one.                      | It ended (finally.) // Next one.
        no capital. after the stop                         | no capital. after the stop
        He paused. "'Hello,' she said."                    | He paused. // "'Hello,' she said."
        It cost a lot. $50 was spent.                      | It cost a lot. // $50 was spent.
        It was cold. -3 degrees by noon.                   | It was cold. // -3 degrees by noon.
        Pay up. $ signs abound.                            | Pay up. $ signs abound.
        Chapter 12. 1984 was a year.                       | Chapter 12. // 1984 was a year.""",
    )
    fun splits(text: String, expected: String) {
        assertEquals(expected.split(" // ").map { it.trim() }, split(text.trim()))
    }
}
