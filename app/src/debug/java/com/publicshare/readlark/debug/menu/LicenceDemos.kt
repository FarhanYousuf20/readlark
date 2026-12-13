// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.screens.settings.LicenceEntry

/** The start of the Apache License 2.0, standing in for the full texts the build supplies (P4-14). */
private val APACHE_EXCERPT = listOf(
    "Apache License\nVersion 2.0, January 2004\nhttp://www.apache.org/licenses/",
    "TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION",
    "1. Definitions.",
    "\"License\" shall mean the terms and conditions for use, reproduction, and distribution as defined by " +
        "Sections 1 through 9 of this document.",
    "\"Licensor\" shall mean the copyright owner or entity authorized by the copyright owner that is granting " +
        "the License.",
    "\"Legal Entity\" shall mean the union of the acting entity and all other entities that control, are " +
        "controlled by, or are under common control with that entity.",
).joinToString("\n\n")

/** ST5-licences: the mockup's eight entries, in its order. */
@Composable
internal fun fakeLicences(): List<LicenceEntry> {
    val apache = stringResource(R.string.licence_apache)
    return listOf(
        LicenceEntry("kokoro", stringResource(R.string.licence_kokoro), apache, APACHE_EXCERPT),
        LicenceEntry("mediapipe", "MediaPipe Text-to-Speech", apache, APACHE_EXCERPT),
        LicenceEntry("media3", "AndroidX Media3", apache, APACHE_EXCERPT),
        LicenceEntry("pdf", "AndroidX PDF", apache, APACHE_EXCERPT),
        LicenceEntry("pdfbox", "PdfBox-Android", apache, APACHE_EXCERPT),
        LicenceEntry(
            "manrope",
            stringResource(R.string.licence_manrope),
            stringResource(R.string.licence_ofl),
            "",
        ),
        LicenceEntry("symbols", stringResource(R.string.licence_material_symbols), apache, APACHE_EXCERPT),
        LicenceEntry(
            "phonon",
            stringResource(R.string.licence_phonon),
            stringResource(R.string.licence_model_card),
            "",
        ),
    )
}
