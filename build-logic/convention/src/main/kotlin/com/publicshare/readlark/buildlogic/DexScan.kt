// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Lists the classes an APK defines, from the `class_defs` of each `classes*.dex` (dex format:
 * header, `string_ids`, `type_ids`, `class_defs`). Used to prove the debug demo menu never ships (P1-08).
 */
object DexScan {
    fun definedClassesInApk(apk: File): List<String> = ZipFile(apk).use { zip ->
        zip.entries().asSequence()
            .filter { DEX_ENTRY.matches(it.name) }
            .flatMap { entry -> definedClasses(zip.getInputStream(entry).use { it.readBytes() }) }
            .toList()
    }

    /** Type descriptors such as `Lcom/example/Foo;`, one per class the dex defines. */
    fun definedClasses(dex: ByteArray): List<String> {
        require(dex.size >= HEADER_SIZE && String(dex, 0, MAGIC.length, Charsets.US_ASCII) == MAGIC) { "not a dex file" }
        val b = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val stringIds = b.getInt(STRING_IDS_OFF)
        val typeIds = b.getInt(TYPE_IDS_OFF)
        val classDefsSize = b.getInt(CLASS_DEFS_SIZE)
        val classDefs = b.getInt(CLASS_DEFS_OFF)
        return List(classDefsSize) { i ->
            val typeIndex = b.getInt(classDefs + i * CLASS_DEF_SIZE)
            val stringIndex = b.getInt(typeIds + typeIndex * Int.SIZE_BYTES)
            readString(dex, b.getInt(stringIds + stringIndex * Int.SIZE_BYTES))
        }
    }

    /** `string_data_item`: a ULEB128 UTF-16 length, then MUTF-8 bytes ending in 0. */
    private fun readString(dex: ByteArray, offset: Int): String {
        var p = offset
        while (dex[p].toInt() and ULEB_MORE != 0) p++
        val start = ++p
        while (dex[p].toInt() != 0) p++
        return String(dex, start, p - start, Charsets.UTF_8)
    }

    /**
     * What a build must not contain if [menuExpected] is false, or must contain if true: classes in
     * the debug package, and the menu activity in the merged manifest. Returns the problems found.
     */
    fun debugMenuProblems(classes: List<String>, manifest: String, menuExpected: Boolean): List<String> {
        val menuClasses = classes.filter { it.startsWith(DEBUG_PACKAGE) }
        val menuInManifest = MENU_ACTIVITY in manifest
        return if (menuExpected) {
            buildList {
                if (menuClasses.isEmpty()) add("no class in $DEBUG_PACKAGE was found; the dex scan may be broken")
                if (!menuInManifest) add("the merged manifest has no $MENU_ACTIVITY")
            }
        } else {
            menuClasses.map { "ships a debug class: $it" } +
                listOfNotNull("the merged manifest declares $MENU_ACTIVITY".takeIf { menuInManifest })
        }
    }

    val DEBUG_PACKAGE = "L" + NAMESPACE_ROOT.replace('.', '/') + "/debug/"
    const val MENU_ACTIVITY = "DebugMenuActivity"

    private val DEX_ENTRY = Regex("classes\\d*\\.dex")
    private const val MAGIC = "dex\n"
    private const val HEADER_SIZE = 0x70
    private const val STRING_IDS_OFF = 0x3C
    private const val TYPE_IDS_OFF = 0x44
    private const val CLASS_DEFS_SIZE = 0x60
    private const val CLASS_DEFS_OFF = 0x64
    private const val CLASS_DEF_SIZE = 32
    private const val ULEB_MORE = 0x80
}
