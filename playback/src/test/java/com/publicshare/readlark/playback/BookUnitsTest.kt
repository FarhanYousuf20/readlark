// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.text.PauseAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** A voice change re-keys the loaded units in one swap (crash and ANR audit, 9 Dec 2026). */
class BookUnitsTest {
    private fun unit(i: Int, voice: String = "a") =
        PlayUnit("u$i", PauseAfter.SENTENCE, 10, SegmentKey("$voice$i"), i / 40, i % 40, i / 5)

    private fun book(parts: Int, perPart: Int) = BookUnits(startPart = 0, lastPart = parts).apply {
        (0 until parts).forEach { p -> append(p, (0 until perPart).map { unit(p * perPart + it) }) }
    }

    @Test fun aReKeyReplacesTheWholeListAtOnceAndAReaderKeepsItsSnapshot() {
        val units = book(parts = 3, perPart = 4)
        val before = units.snapshot()
        units.rekey { i, u -> if (i < 2) u else unit(i, voice = "b") }
        assertEquals("a reader holding the old list sees it whole", "a5", before[5].key.hex)
        assertEquals(listOf("a0", "a1"), (0..1).map { units[it].key.hex })
        assertEquals((2 until 12).map { "b$it" }, (2 until 12).map { units[it].key.hex })
        assertEquals(12, units.size)
    }

    @Test fun aLongBookReKeysQuickly() {
        val units = book(parts = 50, perPart = 400) // 20,000 units: a long book wholly loaded
        val keyed = units.snapshot().map { it.copy(key = SegmentKey("b" + it.text)) }
        val start = System.nanoTime()
        units.rekey { i, _ -> keyed[i] }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertSame(keyed[19_999], units[19_999])
        // Per-element copy-on-write took 20,000 copies of a 20,000-element array here.
        assert(ms < LIMIT_MS) { "re-keyed 20,000 units in $ms ms" }
    }

    private companion object {
        const val LIMIT_MS = 200L
    }
}
