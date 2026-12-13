// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.security.MessageDigest

/**
 * P1-05: the icons in the app are exactly the set in design/DESIGN_SYSTEM.md › Iconography, each
 * one the Material Symbols Rounded file recorded in third_party/material-symbols/icons.tsv.
 */
class IconSetTest {
    private val root = File(System.getProperty("readlark.repoRoot") ?: error("readlark.repoRoot is not set"))
    private val drawables = File("src/main/res/drawable")

    /** (symbol, style) rows of the Iconography table. */
    private val designList: List<Pair<String, String>> by lazy {
        val md = File(root, "design/DESIGN_SYSTEM.md").readText()
        val table = md.substringAfter("| Symbol | Style | Used for |").substringBefore("\n\n")
        Regex("""^\| `([a-z0-9_]+)` \| (filled|outlined) \|""", RegexOption.MULTILINE)
            .findAll(table).map { it.groupValues[1] to it.groupValues[2] }.toList()
    }

    private val manifest: List<List<String>> by lazy {
        File(root, "third_party/material-symbols/icons.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
    }

    @Test
    fun `AppIcon is exactly the DESIGN_SYSTEM list`() {
        assertEquals(38, designList.size, "rows in the Iconography table")
        val app = AppIcon.entries.map { it.symbol to if (it.name.endsWith("Filled")) "filled" else "outlined" }
        assertEquals(designList.sortedBy { it.first }, app.sortedBy { it.first })
    }

    @Test
    fun `only play and pause are filled`() {
        val filled = designList.filter { it.second == "filled" }.map { it.first }.toSet()
        assertEquals(setOf("play_arrow", "pause"), filled)
    }

    @Test
    fun `every drawable is the recorded upstream file, with only the tint attribute changed`() {
        assertEquals(designList.map { it.first }.sorted(), manifest.map { it[0] }.sorted())
        manifest.forEach { row ->
            val symbol = row[0]
            val drawable = row[2]
            val upstream = row[3]
            val sha = row[4]
            val file = File(drawables, "$drawable.xml")
            assertTrue(file.exists(), "missing $file")
            val text = file.readText()
            assertEquals(1, text.split(PLATFORM_TINT).size - 1, "$symbol: tint must be $PLATFORM_TINT")
            assertEquals(sha, sha256(text.replace(PLATFORM_TINT, UPSTREAM_TINT)), "$symbol differs from $upstream")
            assertTrue(upstream.contains("/materialsymbolsrounded/"), "$symbol must come from the Rounded set")
        }
    }

    @Test
    fun `no other icon drawables ship`() {
        val launcher = setOf("ic_launcher_foreground", "ic_launcher_monochrome")
        val icons = drawables.listFiles()!!.map { it.nameWithoutExtension }
            .filter { it.startsWith("ic_") }.toSet() - launcher
        assertEquals(manifest.map { it[2] }.toSet(), icons)
    }

    private fun sha256(s: String) =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val UPSTREAM_TINT = "?attr/colorControlNormal"
        const val PLATFORM_TINT = "?android:attr/colorControlNormal"
    }
}
