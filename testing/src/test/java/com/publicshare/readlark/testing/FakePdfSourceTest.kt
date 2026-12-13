// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.URI

class FakePdfSourceTest {
    private val source = FakePdfSource.withSamples()

    @Test fun pagesLoadLazily() = runTest {
        val opened = source.open(SampleBooks.quietEngine.uri) as PdfOpenResult.Opened
        opened.document.use { doc ->
            assertEquals(2, doc.pageCount)
            assertTrue(source.pagesRead.isEmpty())
            val second = doc.page(1)
            assertEquals(listOf(SampleBooks.quietEngine.uri to 1), source.pagesRead)
            assertEquals("THE QUIET ENGINE", second.lines.first().text)
            assertEquals("128", second.lines.last().text)
        }
        assertEquals(0, source.openDocuments)
    }

    @Test fun lockedDamagedAndUnknownFilesFailAtOpen() = runTest {
        assertEquals(PdfOpenResult.Failed(PdfOpenError.LOCKED), source.open(SampleBooks.locked.uri))
        assertEquals(PdfOpenResult.Failed(PdfOpenError.DAMAGED), source.open(SampleBooks.damaged.uri))
        assertEquals(PdfOpenResult.Failed(PdfOpenError.ACCESS_LOST), source.open(URI("content://gone/1")))
    }

    @Test fun badPagesComeBackEmptyWithAReason() = runTest {
        val scanned = (source.open(SampleBooks.withScannedPage.uri) as PdfOpenResult.Opened).document
        assertEquals(PageStatus.SCANNED, scanned.page(1).status)
        val failed = (source.open(SampleBooks.withFailedPage.uri) as PdfOpenResult.Opened).document
        assertEquals(PageStatus.FAILED, failed.page(1).status)
        assertTrue(failed.page(1).lines.isEmpty())
    }

    @Test fun androidxPdfShapeHasNoFontSizesAndLongBooksAreStable() {
        val plain = SampleBooks.quietEngine.withoutFontSizes()
        assertNull(plain.pages[0].lines[0].fontSizePt)
        assertEquals(SampleBooks.long(800), SampleBooks.long(800))
        assertEquals(800, SampleBooks.long(800).pages.size)
    }
}
