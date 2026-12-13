// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import androidx.test.uiautomator.By
import org.junit.runner.RunWith

/**
 * P2-03 Done when: on each route, kill the process in the background and come back to the same
 * route, scroll position and open sheet (00-overview "Process death"); then back closes a sheet
 * before the screen, and the back stack survived too. Routes are reached by tapping, as a user would.
 */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per route and per sheet, as the Done when line asks
class ProcessDeathE2eTest {
    private val device = Device()

    @Before fun fresh() = device.clearApp()

    @After fun stop() = device.forceStop()

    /** Opens the Library, taps [path] (route titles, or a button's words from [LABELS]), checks [title]. */
    private fun goTo(title: String, path: List<String> = emptyList()) {
        device.skipWelcome() // these tests are about the Library's routes, not first run
        device.launchFresh()
        assertEquals("Library", device.routeTitle())
        // Every button on the way is labelled with its route's title. Wait for each screen to arrive
        // before the next tap: the next label may exist on the outgoing screen too.
        path.forEach {
            device.tap(LABELS[it] ?: it)
            assertEquals(it, device.waitForRoute(it))
        }
        assertEquals(title, device.routeTitle())
    }

    /** The Library with [count] seeded books, from a fresh start (P4-04: the Library is real). */
    private fun libraryWithBooks(count: Int = BOOKS) {
        device.seedBooks(count)
        goTo("Library")
        device.waitFor("${Device.BOOK}01")
    }

    /** Scroll, die, come back: same route, same top row at the same height; back goes to [parent]. */
    private fun survivesWithScroll(
        title: String,
        parent: String?,
        rows: String = Device.ROW,
        resume: () -> Unit = { device.resume() },
    ) {
        device.scrollSome()
        val before = device.topRow(rows)
        assertTrue("scrolled past the first rows", before.first != "${rows}1" && before.first != "${rows}01")
        device.killInBackground()
        resume()
        assertEquals(title, device.routeTitle())
        assertEquals("same row at the same height", before, device.topRow(rows))
        device.ui.pressBack()
        if (parent != null) assertEquals("back stack restored", parent, device.waitForRoute(parent))
    }

    @Test fun library() {
        libraryWithBooks()
        survivesWithScroll("Library", parent = null, rows = Device.BOOK)
    }

    /** The Reader (P4-08d) is headed by its book and has no list yet (its page arrives with P4-10). */
    @Test fun reader() {
        libraryWithBooks()
        val book = "${Device.BOOK}01"
        device.tap(book)
        assertEquals(book, device.waitForRoute(book))
        device.killInBackground()
        device.resume()
        assertEquals("the same book's Reader", book, device.waitForRoute(book))
        device.ui.pressBack()
        assertEquals("back stack restored", "Library", device.waitForRoute("Library"))
    }

    /** F01 "paste text kept in SavedStateHandle": the typed text survives process death. */
    @Test fun paste() {
        goTo("Paste text", listOf("Paste text"))
        device.ui.findObject(By.pkg(APP).focused(true)).text = PASTED
        device.waitFor(PASTED)
        device.killInBackground()
        device.resume()
        assertEquals("Paste text", device.routeTitle())
        device.waitFor(PASTED)
        device.ui.pressBack()
        if (!device.sees("Discard")) device.ui.pressBack() // the first Back may only hide the keyboard
        device.tap("Discard")
        assertEquals("back stack restored", "Library", device.waitForRoute("Library"))
    }

    /**
     * VO1 is real (P5-05): its list fits one screen, so as for ST2 to ST4 the route and the back
     * stack survive. Its scroll is `rememberScrollState`, which is saved with the route.
     */
    @Test fun voices() {
        libraryWithBooks(count = 1)
        device.tap("Voice: Phone voice. Change voice") // the voice chip's description
        assertEquals("Voices", device.waitForRoute("Voices"))
        device.killInBackground()
        device.resume()
        assertEquals("Voices", device.routeTitle())
        device.ui.pressBack()
        assertEquals("back stack restored", "Library", device.waitForRoute("Library"))
    }

    /** ST1 is real (P4-13a): its default speed sheet survives, and back leaves Settings for the Library. */
    @Test fun settings() {
        sheetSurvives("Settings", "speed") {
            goTo("Settings", listOf("Settings"))
            device.tap("Default speed")
        }
        device.ui.pressBack()
        assertEquals("back stack restored", "Library", device.waitForRoute("Library"))
    }

    /** ST2 is real (P4-13b): the route and the back stack survive. */
    @Test fun storage() {
        goTo("Storage", listOf("Settings", "Storage"))
        device.killInBackground()
        device.resume()
        assertEquals("Storage", device.routeTitle())
        device.ui.pressBack()
        assertEquals("back stack restored", "Settings", device.waitForRoute("Settings"))
    }

    /** ST3 is real (P4-14a): the route and the back stack survive. */
    @Test fun diagnostics() {
        goTo("Diagnostics", listOf("Settings", "Diagnostics"))
        device.killInBackground()
        device.resume()
        assertEquals("Diagnostics", device.routeTitle())
        device.ui.pressBack()
        assertEquals("back stack restored", "Settings", device.waitForRoute("Settings"))
    }

    /** ST4 is real (P4-14b): the route and the back stack survive. */
    @Test fun about() {
        goTo("About", listOf("Settings", "About"))
        device.killInBackground()
        device.resume()
        assertEquals("About", device.routeTitle())
        device.ui.pressBack()
        assertEquals("back stack restored", "Settings", device.waitForRoute("Settings"))
    }

    /** ST5 (P4-14b), reached from About as in the design: an open licence survives; Back returns to the list. */
    @Test fun licences() {
        goTo("Licences", listOf("Settings", "About", "Licences"))
        device.tap(OPEN_LICENCE)
        assertEquals(OPEN_LICENCE, device.waitForRoute(OPEN_LICENCE))
        device.killInBackground()
        device.resume()
        assertEquals("the open licence survives", OPEN_LICENCE, device.routeTitle())
        device.ui.pressBack()
        assertEquals("back to the list", "Licences", device.waitForRoute("Licences"))
        device.ui.pressBack()
        assertEquals("back stack restored", "About", device.waitForRoute("About"))
    }

    private companion object {
        /** Buttons whose words differ from their route's title (ST1's "About Readlark", per the design). */
        val LABELS = mapOf("About" to "About Readlark")
        const val WELCOME = "Your PDFs, read aloud. Even with the screen off."

        /** A licence near the top of the generated list (sorted by name). */
        const val OPEN_LICENCE = "Android App Startup Runtime"

        const val READER_BOOK = "${Device.BOOK}01"
        const val BOOKS = 30
        const val PASTED = "It was a quiet engine, and it ran all night."
    }

    /** ON1 is real (P4-15), headed by its headline; it survives process death. */
    @Test fun onboarding() {
        device.launchFresh("debug.menu.DebugMenuActivity", mapOf("screen" to "route-Onboarding"))
        assertEquals(WELCOME, device.routeTitle())
        device.killInBackground()
        device.resume("debug.menu.DebugMenuActivity")
        assertEquals(WELCOME, device.waitForRoute(WELCOME))
    }

    /** Opens a sheet with [open] over [title], dies, comes back with it open; back closes it, then the screen. */
    private fun sheetSurvives(title: String, code: String, open: () -> Unit) {
        open()
        assertTrue(device.sheetOpen(code))
        device.killInBackground()
        device.resume()
        assertTrue("sheet restored", device.sheetOpen(code))
        device.ui.pressBack()
        assertTrue("back closes the sheet first", device.sheetGone(code))
        assertEquals("and leaves the screen", title, device.routeTitle())
    }

    /** The Reader of the first seeded book, then [path]: the chip or menu items that open a sheet. */
    private fun readerSheet(vararg path: String) {
        libraryWithBooks(count = 1)
        device.tap(READER_BOOK)
        assertEquals(READER_BOOK, device.waitForRoute(READER_BOOK))
        path.forEach(device::tap)
    }

    @Test fun bookActionsSheet() = sheetSurvives("Library", "book-actions") {
        libraryWithBooks(count = 1)
        device.longPress("${Device.BOOK}01")
    }

    @Test fun speedSheet() = sheetSurvives(READER_BOOK, "speed") { readerSheet("Speed 1.0 times. Change speed") }

    @Test fun sleepTimerSheet() = sheetSurvives(READER_BOOK, "sleep-timer") { readerSheet("Sleep timer off") }

    @Test fun textSizeSheet() = sheetSurvives(READER_BOOK, "text-size") { readerSheet("More options", "Text size") }

    @Test fun removeConfirmDialog() {
        libraryWithBooks(count = 1)
        device.longPress("${Device.BOOK}01")
        device.tap("Remove from library")
        val dialog = "Remove \"${Device.BOOK}01\"?" // LB5, P4-05
        device.waitFor(dialog)
        device.killInBackground()
        device.resume()
        device.waitFor(dialog)
        device.ui.pressBack()
        assertTrue("back closes the dialog", device.gone(dialog))
        assertEquals("Library", device.routeTitle())
    }
}
