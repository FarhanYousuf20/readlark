// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract.pdfbox

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.Process
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.ScanRules
import com.publicshare.readlark.text.TextLine
import com.publicshare.readlark.text.TextTuning
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * PdfBox text extraction in the isolated `:pdf` process (P4-03b, A5 T-01): a crafted PDF that
 * breaks the parser takes down only this process, which has no access to the app's files, and its
 * memory is capped. Used on phones whose platform cannot give androidx.pdf the page text.
 * A page that runs far past its budget kills the process; the app marks it failed and reconnects.
 */
class PdfBoxTextService : Service() {
    private val documents = ConcurrentHashMap<Int, PDDocument>()
    private val handles = AtomicInteger()
    private lateinit var watchdog: Handler

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        watchdog = Handler(HandlerThread("pdf-watchdog").apply { start() }.looper)
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onDestroy() {
        documents.values.forEach { runCatching { it.close() } }
        documents.clear()
        watchdog.looper.quitSafely()
        super.onDestroy()
    }

    private val binder = object : IPdfTextService.Stub() {
        /**
         * The failure is the answer: a code the app maps to E-IMP-02 or -03. Any exception PdfBox throws
         * on a broken file is that answer too, and a load that never ends is stopped by the watchdog as a
         * page is (audit DS-02): the process dies and the app reads it as a damaged file.
         */
        @Suppress("SwallowedException", "TooGenericExceptionCaught")
        override fun open(pdf: ParcelFileDescriptor): Int {
            val kill = Runnable { Process.killProcess(Process.myPid()) }
            watchdog.postDelayed(kill, OPEN_KILL_AFTER_MILLIS)
            return try {
                val document = ParcelFileDescriptor.AutoCloseInputStream(pdf).use {
                    PDDocument.load(it, "", MemoryUsageSetting.setupMainMemoryOnly(MAX_MEMORY_BYTES))
                }
                handles.incrementAndGet().also { documents[it] = document }
            } catch (e: InvalidPasswordException) {
                NEEDS_PASSWORD
            } catch (e: Exception) {
                UNREADABLE
            } finally {
                watchdog.removeCallbacks(kill)
            }
        }

        override fun pageCount(handle: Int): Int = documents[handle]?.numberOfPages ?: 0

        override fun title(handle: Int): String? =
            runCatching { documents[handle]?.documentInformation?.title }.getOrNull()

        @Suppress("TooGenericExceptionCaught", "SwallowedException") // I11: a page that breaks PdfBox fails alone.
        override fun page(handle: Int, index: Int): Bundle {
            val document = documents[handle] ?: return PdfBoxPage.pack(PdfBoxPage.failed(index))
            val kill = Runnable { Process.killProcess(Process.myPid()) }
            watchdog.postDelayed(kill, KILL_AFTER_MILLIS)
            return try {
                PdfBoxPage.pack(read(document, index))
            } catch (e: Exception) {
                PdfBoxPage.pack(PdfBoxPage.failed(index))
            } finally {
                watchdog.removeCallbacks(kill)
            }
        }

        override fun close(handle: Int) {
            documents.remove(handle)?.close()
        }
    }

    private fun read(document: PDDocument, index: Int): PageText {
        val page = document.getPage(index)
        val box = page.cropBox
        val lines = LineStripper(index).lines(document)
        val chars = lines.sumOf { line -> line.text.count { !it.isWhitespace() } }
        return when {
            lines.sumOf { it.text.length + 1 } > TextTuning.MAX_PAGE_CHARS -> PdfBoxPage.failed(index)
            ScanRules.isScan(chars, hasImages(page)) ->
                PageText(index, box.width, box.height, emptyList(), PageStatus.SCANNED)
            else -> PageText(index, box.width, box.height, lines, PageStatus.OK)
        }
    }

    private fun hasImages(page: PDPage): Boolean {
        val resources = page.resources ?: return false
        return resources.xObjectNames.any { resources.isImageXObject(it) }
    }

    /** Collects one page's lines in content order, each with its box (top-left origin) and font size. */
    private class LineStripper(index: Int) : PDFTextStripper() {
        private val out = mutableListOf<TextLine>()
        private val text = StringBuilder()
        private val positions = mutableListOf<TextPosition>()

        init {
            startPage = index + 1
            endPage = index + 1
            sortByPosition = false // columns stay apart; layout cleanup orders them (§4.1)
        }

        fun lines(document: PDDocument): List<TextLine> {
            getText(document)
            finishLine()
            return out
        }

        override fun writeString(string: String, textPositions: List<TextPosition>) {
            text.append(string)
            positions += textPositions
        }

        override fun writeWordSeparator() {
            text.append(' ')
        }

        override fun writeLineSeparator() = finishLine()

        private fun finishLine() {
            if (text.isNotBlank() && positions.isNotEmpty()) {
                val bounds = PdfRect(
                    positions.minOf { it.xDirAdj },
                    positions.minOf { it.yDirAdj - it.heightDir },
                    positions.maxOf { it.xDirAdj + it.widthDirAdj },
                    positions.maxOf { it.yDirAdj },
                )
                val sizes = positions.map { it.fontSizeInPt }.sorted()
                out += TextLine(text.toString(), bounds, sizes[sizes.size / 2])
            }
            text.setLength(0)
            positions.clear()
        }
    }

    companion object {
        const val NEEDS_PASSWORD = -1
        const val UNREADABLE = -2

        /** [A, new] The most memory PdfBox may use for one document: the "memory cap" of A5 T-01. */
        const val MAX_MEMORY_BYTES = 256L * 1024 * 1024

        /** [A, new] Twice the 2 s page budget: past this the parser is stuck, so the process ends. */
        const val KILL_AFTER_MILLIS = 2 * TextTuning.MAX_PAGE_MILLIS

        /** [A] A load of the largest PDF on a slow phone takes seconds; one that runs this long never ends. */
        const val OPEN_KILL_AFTER_MILLIS = 60_000L
    }
}
