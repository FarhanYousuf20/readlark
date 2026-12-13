// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.net.Uri
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P2-02 with a fake import: what the user sees for each import outcome (F01, F11, A4 errors). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IncomingShareHandlerTest {
    private val uri = Uri.parse("content://com.example.files/doc/42")
    private val sha = "ab".repeat(32)
    private val outcomes = ArrayDeque<ImportOutcome>()
    private val imported = mutableListOf<Uri>()
    private val importer = PdfImporter { imported += it; outcomes.removeFirst() }
    private val paste = PasteDraft()
    private val handler = IncomingShareHandler(importer, paste, CoroutineScope(UnconfinedTestDispatcher()))
    private val events = mutableListOf<AppEvent>()

    init {
        CoroutineScope(UnconfinedTestDispatcher()).let { scope ->
            scope.launch { handler.events.collect { events += it } }
        }
    }

    private fun share(outcome: ImportOutcome) {
        outcomes += outcome
        handler.handle(IncomingShare.File(uri))
    }

    private fun snackbars() = events.filterIsInstance<AppEvent.Snackbar>().map { it.message }

    @Test fun aSharedPdfOpensTheReader() { // F11-AT09, F01-AT03 (in-process part)
        share(ImportOutcome.Imported(sha, alreadyInLibrary = false))
        assertEquals(listOf(uri), imported)
        assertEquals(Route.Reader(sha), (events.single() as AppEvent.Open).route)
    }

    @Test fun theSameFileAgainOpensItAndSaysSo() { // F01 "Same file shared twice"
        share(ImportOutcome.Imported(sha, alreadyInLibrary = true))
        assertEquals(Route.Reader(sha), (events.first() as AppEvent.Open).route)
        assertEquals(listOf(R.string.import_already_in_library), snackbars())
    }

    @Test fun notAPdfShowsEImp01AndOpensNothing() { // F01-AT07
        share(ImportOutcome.NotPdf)
        assertEquals(listOf(R.string.error_imp_01), snackbars())
        assertTrue(events.none { it is AppEvent.Open })
    }

    @Test fun anUnreadableShareCanBeTriedAgain() { // E-IMP-03 "Snackbar with Try again"
        share(ImportOutcome.Unreadable)
        val snackbar = events.single() as AppEvent.Snackbar
        assertEquals(R.string.error_imp_03, snackbar.message)
        assertEquals(R.string.action_try_again, snackbar.action)
        outcomes += ImportOutcome.Imported(sha, alreadyInLibrary = false)
        snackbar.onAction()
        assertEquals(listOf(uri, uri), imported)
        assertEquals(Route.Reader(sha), (events.last() as AppEvent.Open).route)
    }

    @Test fun outOfSpaceShowsEStoTwoWithOpenStorage() { // E-STO-02 "Dialog, Open storage"
        share(ImportOutcome.NoSpace)
        val dialog = events.single() as AppEvent.Dialog
        assertEquals(R.string.error_sto_02, dialog.message)
        assertEquals(R.string.action_open_storage, dialog.confirm)
        dialog.onConfirm()
        assertEquals(Route.Storage, (events.last() as AppEvent.Open).route)
    }

    @Test fun sharedTextWaitsForPasteAndOpensIt() {
        handler.handle(IncomingShare.Text("It was a quiet engine."))
        assertEquals(Route.Paste, (events.single() as AppEvent.Open).route)
        assertEquals("It was a quiet engine.", paste.take())
        assertEquals(null, paste.take())
    }

    @Test fun anUnsupportedLinkShowsEImp01() {
        handler.handle(IncomingShare.Unsupported)
        assertEquals(listOf(R.string.error_imp_01), snackbars())
        assertTrue(imported.isEmpty())
    }
}
