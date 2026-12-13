// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import com.publicshare.readlark.text.PdfOpenResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A5 T-01: PdfBox parses PDFs in the isolated `:pdf` process, never in the app's own. */
@RunWith(AndroidJUnit4::class)
class PdfProcessTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun pdfBoxRunsInTheIsolatedPdfProcess() = runBlocking {
        val file = File(context.cacheDir, "proc.pdf").also { TestPdfs.text(it, pages = 1, lines = 2) }
        try {
            val opened = PdfBoxTextSource(context).open(file.toURI()) as PdfOpenResult.Opened
            opened.document.use { doc ->
                doc.page(0)
                val ps = shell("ps -A -o USER,NAME")
                // "<package>:pdf" on API 28; "<package>:pdf:<service class>" on newer Android.
                val pdf = ps.lines().map { it.trim().split(SPACES) }
                    .filter { it.size == 2 && it[1].split(':').getOrNull(1) == "pdf" }
                assertTrue("no :pdf process in\n$ps", pdf.isNotEmpty())
                assertTrue("not isolated: $pdf", pdf.all { ISOLATED_USER.matches(it[0]) })
            }
        } finally {
            file.delete()
        }
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText()
    }

    private companion object {
        val SPACES = Regex("\\s+")

        /** Isolated processes run as u0_iNN users. */
        val ISOLATED_USER = Regex("u\\d+_i\\d+")
    }
}
