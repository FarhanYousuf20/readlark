// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class DexScanTest {
    /** A minimal dex: header, string data, string_ids, type_ids, class_defs (only what the scan reads). */
    private fun dex(types: List<String>, defined: List<Int>): ByteArray {
        val data = ByteArrayOutputStream()
        val stringOffsets = mutableListOf<Int>()
        val dataStart = 0x70
        types.forEach { t ->
            stringOffsets += dataStart + data.size()
            data.write(t.length) // ULEB128, one byte for short names
            data.write(t.toByteArray())
            data.write(0)
        }
        val stringIds = dataStart + data.size()
        val typeIds = stringIds + 4 * types.size
        val classDefs = typeIds + 4 * types.size
        val b = ByteBuffer.allocate(classDefs + 32 * defined.size).order(ByteOrder.LITTLE_ENDIAN)
        b.put("dex\n035\u0000".toByteArray())
        b.putInt(0x38, types.size).putInt(0x3C, stringIds)
        b.putInt(0x40, types.size).putInt(0x44, typeIds)
        b.putInt(0x60, defined.size).putInt(0x64, classDefs)
        b.position(dataStart); b.put(data.toByteArray())
        stringOffsets.forEachIndexed { i, off -> b.putInt(stringIds + 4 * i, off) }
        types.indices.forEach { b.putInt(typeIds + 4 * it, it) }
        defined.forEachIndexed { i, t -> b.putInt(classDefs + 32 * i, t) }
        return b.array()
    }

    private val menu = DexScan.DEBUG_PACKAGE + "menu/DebugMenuActivity;"
    private val app = "Lcom/publicshare/readlark/MainActivity;"

    @Test fun `lists defined classes, not every referenced type`() {
        val bytes = dex(listOf(app, "Ljava/lang/Object;", menu), defined = listOf(0, 2))
        assertEquals(listOf(app, menu), DexScan.definedClasses(bytes))
    }

    @Test fun `release with a debug class or the menu activity fails`() {
        val problems = DexScan.debugMenuProblems(listOf(app, menu), "<activity android:name=\".debug.menu.DebugMenuActivity\"/>", false)
        assertEquals(2, problems.size)
        assertTrue(problems[0].contains(menu))
    }

    @Test fun `clean release passes, and a debug build without the menu fails`() {
        assertEquals(emptyList<String>(), DexScan.debugMenuProblems(listOf(app), "<manifest/>", false))
        assertEquals(2, DexScan.debugMenuProblems(listOf(app), "<manifest/>", true).size)
        assertEquals(emptyList<String>(), DexScan.debugMenuProblems(listOf(menu), "DebugMenuActivity", true))
    }

    @Test fun `rejects a file that is not dex`() {
        assertThrows<IllegalArgumentException> { DexScan.definedClasses(ByteArray(0x70)) }
    }
}
