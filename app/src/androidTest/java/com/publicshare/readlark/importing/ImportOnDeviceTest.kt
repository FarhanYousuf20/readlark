// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.AndroidPdfTextSource
import com.publicshare.readlark.data.extract.DevicePdfTextSource
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.ui.screens.paste.PASTE_LIMIT
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock

/**
 * P4-04 on a device with the real PDF readers (androidx.pdf or PdfBox, per phone) and the
 * metadata title read in the isolated `:pdf` process: F01-AT06 (a password PDF stores nothing),
 * an owner-password PDF still imports, and F01-AT04 (500,000 pasted characters save in 2 s).
 */
@RunWith(AndroidJUnit4::class)
class ImportOnDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
    private val storage = AppStorage(context)
    private val dir = File(context.cacheDir, "import-test").apply { mkdirs() }
    private val started = mutableListOf<String>()
    private val importer = LibraryImporter(
        AndroidContentReader(context),
        storage,
        DevicePdfTextSource(AndroidPdfTextSource(context), PdfBoxTextSource(context)),
        BookTitles(PdfBoxTitleReader(PdfBoxTextSource(context)), ResourceUntitledName(context)),
        NewBooks(db.library(), { started += it }, Clock.systemUTC()),
        ImportTracker(),
    )

    @After fun clean() {
        db.close()
        dir.deleteRecursively()
        storage.libraryDir.listFiles().orEmpty().forEach { it.delete() }
    }

    /** A one-page PDF written with PdfBox, optionally encrypted with [user] / [owner] passwords. */
    private fun pdf(name: String, title: String, user: String? = null, owner: String = "owner-secret"): Uri {
        PDFBoxResourceLoader.init(context)
        val file = File(dir, name)
        PDDocument().use { doc ->
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { text ->
                text.beginText()
                text.setFont(PDType1Font.HELVETICA, FONT_SIZE)
                text.newLineAtOffset(MARGIN, TOP)
                text.showText("The lighthouse keeper wrote everything down.")
                text.endText()
            }
            doc.documentInformation.title = title
            if (user != null) {
                val policy = StandardProtectionPolicy(owner, user, AccessPermission())
                policy.encryptionKeyLength = KEY_BITS
                doc.protect(policy)
            }
            doc.save(file)
        }
        return Uri.fromFile(file)
    }

    @Test fun f01At06APasswordPdfIsRefusedAndNothingIsKept() = runBlocking {
        val outcome = importer.importPdf(pdf("locked.pdf", "Locked Report", user = "open-sesame"))
        assertEquals(ImportOutcome.Locked, outcome)
        assertEquals(0, db.library().observeLibraryOnce().size)
        assertTrue(storage.libraryDir.listFiles().orEmpty().none { it.name.endsWith(".pdf") })
        assertTrue(started.isEmpty())
    }

    @Test fun anOwnerPasswordOnlyPdfImportsWithItsMetadataTitle() = runBlocking {
        val outcome = importer.importPdf(pdf("restricted.pdf", "Measuring Light Loss", user = ""))
        val imported = outcome as ImportOutcome.Imported
        val doc = db.library().get(imported.docSha)!!
        assertEquals("Measuring Light Loss", doc.title)
        assertEquals(1, doc.pageCount)
        assertEquals(listOf(imported.docSha), started)
    }

    @Test fun aPlainPdfTakesItsMetadataTitle() = runBlocking {
        val imported = importer.importPdf(pdf("report-v3.pdf", "Annual Report")) as ImportOutcome.Imported
        assertEquals("Annual Report", db.library().get(imported.docSha)!!.title)
    }

    @Test fun f01At04FiveHundredThousandCharactersSaveInUnderTwoSeconds() = runBlocking {
        val text = buildString {
            while (length < PASTE_LIMIT) append("The quiet engine ran all night, and nobody heard it stop. ")
        }.take(PASTE_LIMIT)
        val saver = PasteSaver(storage, db.library(), Clock.systemUTC())
        val start = SystemClock.elapsedRealtime()
        val outcome = saver.save(text, "")
        val took = SystemClock.elapsedRealtime() - start
        println("F01-AT04 saved $PASTE_LIMIT characters in $took ms")
        assertTrue(outcome is PasteOutcome.Saved)
        assertTrue("took $took ms", took <= SAVE_BUDGET_MS)
        assertEquals(PasteOutcome.TooLong, saver.save(text + "x", ""))
    }

    private suspend fun com.publicshare.readlark.data.library.LibraryDao.observeLibraryOnce() = observeLibrary().first()

    private companion object {
        const val FONT_SIZE = 12f
        const val MARGIN = 72f
        const val TOP = 720f
        const val KEY_BITS = 128
        const val SAVE_BUDGET_MS = 2_000L
    }
}
