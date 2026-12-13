// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * P4-01, I9: both backup rule files include exactly the library database (with its WAL files) and
 * the DataStore folder, and nothing else; the manifest uses them. AT-07 checks a real backup on
 * the emulator (scripts/check-backup.sh).
 */
class BackupRulesTest {
    private val root = File(System.getProperty("readlark.repoRoot") ?: error("readlark.repoRoot is not set"))
    private val xml = File(root, "app/src/main/res/xml")
    private val allowed = setOf(
        "database:library.db",
        "database:library.db-wal",
        "database:library.db-shm",
        "file:datastore/",
    )

    private fun rules(section: Element): Pair<Set<String>, Int> {
        val children = (0 until section.childNodes.length)
            .map { section.childNodes.item(it) }
            .filterIsInstance<Element>()
        val includes = children
            .filter { it.tagName == "include" }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }
        return includes.toSet() to children.count { it.tagName != "include" }
    }

    private fun parse(name: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(xml, name)).documentElement

    @Test fun android12AndUpBackUpAndTransferOnlyTheLibraryAndSettings() {
        val root = parse("data_extraction_rules.xml")
        listOf("cloud-backup", "device-transfer").forEach { tag ->
            val section = root.getElementsByTagName(tag).item(0) as Element
            val (includes, others) = rules(section)
            assertEquals(tag, allowed, includes)
            assertEquals("$tag has only <include>", 0, others)
        }
    }

    @Test fun olderAndroidBacksUpTheSameSet() {
        val (includes, others) = rules(parse("backup_rules.xml"))
        assertEquals(allowed, includes)
        assertEquals(0, others)
    }

    @Test fun theManifestUsesBothFiles() {
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
    }
}
