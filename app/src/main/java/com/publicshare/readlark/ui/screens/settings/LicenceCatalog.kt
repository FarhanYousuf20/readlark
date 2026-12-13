// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import org.json.JSONObject

/**
 * ST5's entries from the list generated at build time (AboutLibraries, `res/raw/aboutlibraries.json`):
 * every runtime dependency plus the hand-kept models, font and icons (app/config/aboutlibraries/).
 * Each entry carries its licence's short name and full text; sorted by name. Pure, for tests.
 */
object LicenceCatalog {
    fun parse(json: String): List<LicenceEntry> {
        val root = JSONObject(json)
        val licences = root.getJSONObject(LICENSES)
        val libraries = root.getJSONArray(LIBRARIES)
        return (0 until libraries.length()).map { i ->
            val lib = libraries.getJSONObject(i)
            val ids = lib.optJSONArray(LICENSES)?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty()
            val used = ids.mapNotNull { licences.optJSONObject(it) }
            LicenceEntry(
                id = lib.getString("uniqueId"),
                name = lib.optString("name").ifBlank { lib.getString("uniqueId") },
                licence = used.joinToString(" / ") { it.optString("name") },
                text = used.joinToString("\n\n") { it.optString("content") },
            )
        }.sortedBy { it.name.lowercase() }
    }

    private const val LIBRARIES = "libraries"
    private const val LICENSES = "licenses"
}
