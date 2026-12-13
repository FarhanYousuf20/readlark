// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.testing.FakeClock
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI

/**
 * U27 (F01): the same content is the same book, with no second row and "Already in your library";
 * and P4-04's refusals: not a PDF (E-IMP-01), locked (E-IMP-02, F01-AT06), damaged or too many
 * pages (E-IMP-03) leave no row and no file. Title rules (F01).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryImporterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
        .allowMainThreadQueries().build()
    private val storage = AppStorage(context)
    private val files = mutableMapOf<Uri, Pair<String?, ByteArray>>()
    private val started = mutableListOf<String>()
    private var metadataTitle: String? = null

    private val content = object : ContentReader {
        override fun open(uri: Uri) = files[uri]?.second?.let(::ByteArrayInputStream)

        override fun size(uri: Uri) = files[uri]?.second?.size?.toLong()

        override fun displayName(uri: Uri) = files[uri]?.first
    }

    /** Opens copies by their content: "LOCKED" needs a password, "DAMAGED" fails, "PAGES=n" has n pages. */
    private val source = object : PdfTextSource {
        override suspend fun open(uri: URI): PdfOpenResult {
            val text = File(uri).readText()
            return when {
                "LOCKED" in text -> PdfOpenResult.Failed(PdfOpenError.LOCKED)
                "DAMAGED" in text -> PdfOpenResult.Failed(PdfOpenError.DAMAGED)
                else -> PdfOpenResult.Opened(document(PAGES.find(text)?.groupValues?.get(1)?.toInt() ?: 1))
            }
        }

        private fun document(pages: Int) = object : PdfTextDocument {
            override val pageCount = pages

            override suspend fun page(index: Int): PageText = error("not read on import")

            override fun close() = Unit
        }
    }

    private val importer = LibraryImporter(
        content,
        storage,
        source,
        BookTitles({ metadataTitle }, { "Untitled PDF" }),
        NewBooks(db.library(), { started += it }, FakeClock()),
        ImportTracker(),
    )

    @After fun close() {
        db.close()
        storage.libraryDir.deleteRecursively()
    }

    private fun pdf(body: String) = "%PDF-1.7\n$body\n%%EOF".toByteArray()

    private fun share(name: String?, bytes: ByteArray): Uri =
        Uri.parse("content://test/${files.size}").also { files[it] = name to bytes }

    private suspend fun rows() = db.library().observeLibrary().first()

    @Test fun u27TheSameContentTwiceIsOneBook() = runTest {
        val bytes = pdf("PAGES=312 The Quiet Engine")
        val first = importer.importPdf(share("The Quiet Engine.pdf", bytes)) as ImportOutcome.Imported
        val second = importer.importPdf(share("copy of it.pdf", bytes)) as ImportOutcome.Imported
        assertEquals(first.docSha, second.docSha)
        assertEquals(false, first.alreadyInLibrary)
        assertEquals(true, second.alreadyInLibrary)
        assertEquals(1, rows().size)
        assertEquals("The Quiet Engine", rows().single().document.title)
        assertEquals(listOf(first.docSha), started) // one extraction job
    }

    @Test fun u27DifferentContentIsADifferentBook() = runTest {
        importer.importPdf(share("a.pdf", pdf("PAGES=2 one")))
        importer.importPdf(share("a.pdf", pdf("PAGES=2 two")))
        assertEquals(2, rows().size)
    }

    @Test fun aNewBookIsStoredWithItsDetails() = runTest {
        val outcome = importer.importPdf(share("Field Notes.pdf", pdf("PAGES=88"))) as ImportOutcome.Imported
        val doc = rows().single().document
        assertEquals(outcome.docSha, doc.docSha)
        assertEquals(SourceType.PDF, doc.sourceType)
        assertEquals(88, doc.pageCount)
        assertEquals(FileState.PRESENT, doc.fileState)
        assertTrue(File(storage.libraryDir, "${doc.docSha}.pdf").exists())
    }

    /** F02-AT04: the same bytes bring back a missing book, with its position. */
    @Test fun reimportingAMissingFileRestoresIt() = runTest {
        val bytes = pdf("PAGES=3")
        val docSha = (importer.importPdf(share("a.pdf", bytes)) as ImportOutcome.Imported).docSha
        db.positions().save(ReadingPositionEntity(docSha, 2, 77, 1, 500, 9))
        db.library().setFileState(docSha, FileState.MISSING)
        File(storage.libraryDir, "$docSha.pdf").delete()
        assertEquals(ImportOutcome.Imported(docSha, true, restored = true), importer.importPdf(share("a.pdf", bytes)))
        assertEquals(77, db.positions().get(docSha)?.charOffset)
        assertEquals(ImportOutcome.Imported(docSha, true, restored = false), importer.importPdf(share("a.pdf", bytes)))
        assertEquals(FileState.PRESENT, db.library().get(docSha)?.fileState)
        assertTrue(File(storage.libraryDir, "$docSha.pdf").exists())
    }

    @Test fun refusalsLeaveNoRowAndNoFile() = runTest {
        assertEquals(ImportOutcome.NotPdf, importer.importPdf(share("notes.docx", "PK\u0003\u0004 word".toByteArray())))
        assertEquals(ImportOutcome.Locked, importer.importPdf(share("contract.pdf", pdf("LOCKED"))))
        assertEquals(ImportOutcome.Unreadable, importer.importPdf(share("bad.pdf", pdf("DAMAGED"))))
        assertEquals(ImportOutcome.Unreadable, importer.importPdf(share("huge.pdf", pdf("PAGES=20001"))))
        assertEquals(ImportOutcome.Unreadable, importer.importPdf(Uri.parse("content://test/gone")))
        assertTrue(rows().isEmpty())
        assertTrue(storage.libraryDir.listFiles().orEmpty().isEmpty())
        assertTrue(started.isEmpty())
    }

    @Test fun theMetadataTitleWinsWhenItIsUsable() = runTest {
        metadataTitle = "  Measuring   Light Loss  "
        importer.importPdf(share("paper-final-v3.pdf", pdf("PAGES=1 x")))
        metadataTitle = "ab"
        importer.importPdf(share("short-title.pdf", pdf("PAGES=1 y")))
        metadataTitle = null
        importer.importPdf(share(null, pdf("PAGES=1 z")))
        val titles = rows().map { it.document.title }.toSet()
        assertEquals(setOf("Measuring Light Loss", "short-title", "Untitled PDF"), titles)
    }

    private companion object {
        val PAGES = Regex("PAGES=(\\d+)")
    }

    @Test fun f01TitleRules() {
        assertEquals("Annual Report", ImportTitles.pdf("Annual Report", "x.pdf"))
        assertEquals("x", ImportTitles.pdf("ab", "x.pdf"))
        assertEquals("x", ImportTitles.pdf("a".repeat(121), "x.pdf"))
        assertEquals("a".repeat(120), ImportTitles.pdf("a".repeat(120), "x.pdf"))
        assertEquals("my.notes", ImportTitles.pdf(null, "my.notes.pdf"))
        assertEquals("", ImportTitles.pdf(null, null))
    }
}
