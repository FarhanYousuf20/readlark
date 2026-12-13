// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.ui.LinkOpener
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * F10-AT04: the Licences list is the one generated at build time (every runtime dependency; the build
 * fails on a licence outside the allowed list or with none), plus the hand-kept models, font and
 * icons; every entry opens a full licence text. F10-AT07 (no browser): a link shows the snackbar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicenceCatalogTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entries = LicenceCatalog.parse(
        context.resources.openRawResource(R.raw.aboutlibraries).use { it.reader().readText() },
    )

    @Test fun f10At04TheHandKeptEntriesAreThere() {
        val ids = entries.map { it.id }.toSet()
        listOf(
            "hexgrad:kokoro-82m", "phonon:phonon-31m", "com.google.mediapipe:tasks-audio",
            "manrope:manrope", "google:material-symbols",
        ).forEach { assertTrue("$it listed", it in ids) }
        assertEquals("SIL Open Font License 1.1", entries.single { it.id == "manrope:manrope" }.licence)
    }

    @Test fun f10At04TheRuntimeDependenciesAreThere() {
        val ids = entries.map { it.id }.toSet()
        listOf(
            "androidx.media3:media3-exoplayer", "androidx.media3:media3-session", "androidx.pdf:pdf-viewer",
            "com.tom-roush:pdfbox-android", "androidx.room:room-runtime",
        ).forEach { assertTrue("$it listed", it in ids) }
        assertTrue("every dependency, not a hand-picked few: ${entries.size}", entries.size > MANY)
    }

    @Test fun f10At04EveryEntryOpensAFullLicenceText() {
        entries.forEach { e ->
            assertTrue("${e.id} names its licence", e.licence.isNotBlank())
            assertTrue("${e.id} has the full text", e.text.length > FULL_TEXT)
        }
    }

    @Test fun f10At07NoBrowserShowsTheSnackbar() = runBlocking {
        shadowOf(context as Application).checkActivities(true) // nothing can open a link
        val events = AppEvents()
        LinkOpener(context, events).open("https://readlark.invalid/source")
        val shown = withTimeout(TIMEOUT_MS) { events.events.first() }
        assertEquals(R.string.error_no_browser, (shown as AppEvent.Snackbar).message)
    }

    private companion object {
        const val MANY = 100
        const val FULL_TEXT = 900 // the shortest full text, Bouncy Castle's, is about 1,100 characters
        const val TIMEOUT_MS = 2_000L
    }
}
