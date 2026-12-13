// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.io.File
import java.util.Locale

/**
 * F06-AT01 and U03: every corpus document's spoken text and anchors match its snapshot byte for
 * byte. F06-AT02 and U06 (I10): the same, with the default locale set to Turkish, Bengali, Arabic
 * and English. Any snapshot change must bump [PIPELINE_VERSION] (§4.7). To rewrite the snapshots
 * after a deliberate change: `./gradlew :text:test -PupdateGoldens=true`, then review the diff.
 */
class GoldenTest {
    @ParameterizedTest(name = "{0} under {1}")
    @MethodSource("cases")
    @Suppress("DefaultLocaleApi") // U06 changes the default locale on purpose, and puts it back.
    fun matchesSnapshot(name: String, locale: String) {
        val saved = Locale.getDefault()
        val actual = try {
            Locale.setDefault(Locale.forLanguageTag(locale))
            render(name)
        } finally {
            Locale.setDefault(saved)
        }
        val file = File(goldenDir, "$name.golden.txt")
        if (update && locale == "en") file.writeText(actual)
        assertEquals(file.readText(), actual, "snapshot $name under default locale $locale")
    }

    companion object {
        private val goldenDir = File(checkNotNull(System.getProperty("readlark.goldenDir")) { "goldenDir unset" })
        private val update = System.getProperty("readlark.updateGoldens") == "true"

        /** English first, so an update run writes the snapshot before the other locales compare. */
        private val LOCALES = listOf("en", "tr", "bn", "ar")

        @JvmStatic
        fun cases(): List<Arguments> = GoldenRender.names.flatMap { name ->
            LOCALES.map { Arguments.of(name, it) }
        }

        fun render(name: String): String = GoldenRender.render(name)
    }
}
