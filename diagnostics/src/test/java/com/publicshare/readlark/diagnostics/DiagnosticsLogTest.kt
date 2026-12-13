// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.Executor
import kotlin.random.Random

/** U32 (F10-AT02, NFR-PRV-01): the ring log's size and age caps, and book data never written. */
class DiagnosticsLogTest {
    @get:Rule val tmp = TemporaryFolder()
    private var clock = 1_800_000_000_000L
    private val now = { clock }
    private val inline = Executor { it.run() }

    private fun log() = DiagnosticsLog(tmp.root, now, writer = inline)

    @Test fun f10At02SixMegabytesStayUnderFive() {
        val log = log()
        val pad = "x".repeat(60)
        var written = 0L
        while (written < 6L * 1024 * 1024) {
            log.log("playback_stall", "duration_ms" to 1234, "voice" to "system:com.google.android.tts", "pad" to pad)
            written += 140
        }
        assertTrue("at most 5 MB: ${log.sizeBytes()}", log.sizeBytes() <= DiagnosticsLog.MAX_BYTES)
        assertTrue("and still logging", log.entries().isNotEmpty())
    }

    @Test fun f10At02EntriesOlderThanSevenDaysAreGone() {
        val log = log()
        log.log("first_audio", "ms" to 800)
        clock += DiagnosticsLog.MAX_AGE_MS + 1
        log.log("first_audio", "ms" to 900)
        assertEquals(listOf("900"), log.entries().map { it.props["ms"] })
    }

    @Test fun newestFirstAndClearDeletesEverything() {
        val log = log()
        log.log("a")
        clock += 1000
        log.log("b")
        assertEquals(listOf("b", "a"), log.entries().map { it.event })
        log.clear()
        assertEquals(emptyList<LogEntry>(), log.entries())
    }

    /** Property: whatever a title, file name or line of text is, it never reaches the file. */
    @Test fun u32BookDataNeverWritten() {
        val log = log()
        val random = Random(32)
        val samples = List(200) {
            val words = List(random.nextInt(1, 6)) { w -> randomWord(random, w == 0) }
            words.joinToString(" ")
        } + listOf("The Quiet Engine", "my book.pdf", "/storage/emulated/0/Download/x.pdf", "content://x/y", "Ada")
        samples.forEach { log.log("import_result", "title" to it, "source" to it, "error_code" to it) }
        val text = tmp.root.listFiles()!!.joinToString("\n") { it.readText() }
        samples.filter { it.length > 3 }.forEach { assertFalse("'$it' leaked", text.contains(it)) }
        assertTrue(text.contains(Safe.REDACTED))
    }

    @Test fun safeValues() {
        assertEquals("1.50", Safe.value(1.5))
        assertEquals("true", Safe.value(true))
        assertEquals("e-sto-01", Safe.value("e-sto-01"))
        assertEquals("redacted", Safe.value("E-STO-01")) // upper case is not a token: codes are logged lower case
        assertEquals("3fa9c2d1", DiagnosticsLog.docTag("3FA9C2D1aaaaaaaabbbbbbbbcccccccc"))
    }

    @Test fun exportHasTheHeaderThenOldestFirst() {
        val log = log()
        log.log("a")
        clock += 1
        log.log("b")
        val out = log.export(listOf("Readlark diagnostics"))
        assertTrue(out.startsWith("Readlark diagnostics"))
        assertTrue(out.indexOf("\ta") < out.indexOf("\tb"))
    }

    private fun randomWord(random: Random, capital: Boolean): String {
        val letters = List(random.nextInt(3, 9)) { 'a' + random.nextInt(26) }.joinToString("")
        return if (capital) letters.replaceFirstChar(Char::uppercaseChar) else letters
    }
}
