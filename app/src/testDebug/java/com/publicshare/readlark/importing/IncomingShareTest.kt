// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P2-02: what each incoming intent means (SY4). Extras are untrusted (A5 surface 1). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IncomingShareTest {
    private val pdf = Uri.parse("content://com.example.files/doc/42")

    @Test fun openWithAPdfIsAFile() {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(pdf, "application/pdf")
        assertEquals(IncomingShare.File(pdf), IncomingShare.from(intent))
    }

    @Test fun shareAPdfIsAFile() {
        val intent = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, pdf)
        assertEquals(IncomingShare.File(pdf), IncomingShare.from(intent))
    }

    @Test fun aDocxIsStillAFileSoItsBytesDecide() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
            .putExtra(Intent.EXTRA_STREAM, pdf)
        assertEquals(IncomingShare.File(pdf), IncomingShare.from(intent))
    }

    @Test fun sharedTextOpensPasteEvenWithAStream() {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "It was a quiet engine.")
            .putExtra(Intent.EXTRA_STREAM, pdf)
        assertEquals(IncomingShare.Text("It was a quiet engine."), IncomingShare.from(intent))
    }

    @Test fun fileAndOtherSchemesAreUnsupported() {
        val path = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("file:///sdcard/book.pdf"), "application/pdf")
        val web = Intent(Intent.ACTION_VIEW).setData(Uri.parse("https://example.com/book.pdf"))
        assertEquals(IncomingShare.Unsupported, IncomingShare.from(path))
        assertEquals(IncomingShare.Unsupported, IncomingShare.from(web))
    }

    @Test fun nothingToTakeMeansJustOpen() {
        assertNull(IncomingShare.from(Intent(Intent.ACTION_MAIN)))
        val blank = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "  ")
        assertNull(IncomingShare.from(blank))
        assertNull(IncomingShare.from(Intent(Intent.ACTION_SEND).setType("application/pdf")))
    }
}
