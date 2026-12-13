// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.File

/** Owner, 12 Dec 2026: `:text` patterns mean the same on Android (ICU) as on the JVM (ASCII classes). */
class PortableRegexTest {
    @Test fun theClassesAreAsciiWhateverTheEngine() {
        assertFalse(portableRegex("""\d""").matches("٣"), "Arabic-Indic digit")
        assertFalse(portableRegex("""\d""").matches("१"), "Devanagari digit")
        assertFalse(portableRegex("""\w""").matches("é"))
        assertFalse(portableRegex("""\s""").matches(" "), "no-break space")
        assertTrue(portableRegex("""a\bé""").containsMatchIn("aé"), "é is not a word character")
        assertTrue(portableRegex("""[\s\d]x""").matches("5x"))
        assertTrue(portableRegex("""\S+""").matches("a.b"))
    }

    @Test fun theyMatchTheJvmsOwnClassesOnAsciiText() {
        val text = "Fig. 3, p. 12-14: e.g. 9:30 at www.example.org/x_y (2021)."
        listOf("""\b\d+\b""", """\w+""", """\s+""", """\S+""", """\bp\.(?= ?\d)""", """(?<![\w-])\d""").forEach { p ->
            val jvm = Regex(p).findAll(text).map { it.range }.toList()
            assertEquals(jvm, portableRegex(p).findAll(text).map { it.range }.toList(), p)
        }
    }

    @Test fun escapesThatStayTheSameAreKept() {
        assertEquals("""\.\(\[\p{L}\$""", PortableRegex.rewrite("""\.\(\[\p{L}\$"""))
    }

    @Test fun classesThatCannotBeWrittenOutAreRefused() {
        assertThrows<IllegalArgumentException> { PortableRegex.rewrite("""\B""") }
        assertThrows<IllegalArgumentException> { PortableRegex.rewrite("""[\D]""") }
    }

    @Test fun everyPatternInTextIsPortable() {
        // A plain Regex( in :text would read differently on a phone than in these tests.
        val sources = File(checkNotNull(System.getProperty("readlark.textSources")) { "textSources unset" })
        val plain = sources.walk().filter { it.extension == "kt" && it.name != "PortableRegex.kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { n, line ->
                    "${file.name}:${n + 1}".takeIf { PLAIN.containsMatchIn(line) }
                }
            }
            .toList()
        assertEquals(emptyList<String>(), plain)
    }

    private companion object {
        val PLAIN = Regex("""(?<![A-Za-z_.])Regex\(|\.toRegex\(""")
    }
}
