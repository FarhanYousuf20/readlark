// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import com.publicshare.readlark.data.extract.DocStatus
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.DocumentWithPosition
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F11 step 3 and F11-AT07: the first book's banner, and the sample offered when it is a scan. */
class FirstImportTest {
    private fun row(status: DocStatus, opened: Boolean = false, sha: String = "a") = RowData(
        DocumentWithPosition(
            DocumentEntity(sha, "Book", SourceType.PDF, 3, 0, FileState.PRESENT, null, 1, 1),
            if (opened) ReadingPositionEntity(sha, 0, 0, 1, 0, 1) else null,
        ),
        status,
        missing = false,
        characters = null,
    )

    @Test fun f11At07AFirstScanOffersTheSample() =
        assertEquals(FirstImport.Scan, firstImportOf(listOf(row(DocStatus.ScanOnly))))

    @Test fun readingTheFirstBook() =
        assertEquals(FirstImport.Reading, firstImportOf(listOf(row(DocStatus.Reading(1, 3)))))

    @Test fun notOnceOpenedOrWithMoreBooksOrReady() {
        assertNull(firstImportOf(listOf(row(DocStatus.ScanOnly, opened = true))))
        assertNull(firstImportOf(listOf(row(DocStatus.ScanOnly), row(DocStatus.Ready, sha = "b"))))
        assertNull(firstImportOf(listOf(row(DocStatus.Ready))))
        assertNull(firstImportOf(emptyList()))
    }
}
