// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.net.Uri
import android.util.Size
import androidx.pdf.PdfDocument
import androidx.pdf.PdfPasswordException
import androidx.pdf.SandboxedPdfLoader
import com.publicshare.readlark.text.PageStatus
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfRect
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import com.publicshare.readlark.text.ScanRules
import com.publicshare.readlark.text.TextLine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URI
import javax.inject.Inject

/**
 * [PdfTextSource] over androidx.pdf (ARCHITECTURE §4.1, A1). Parsing runs in the library's
 * sandboxed, isolated service process, never in ours (A5 T-01). Lines come from the page text
 * (one per "\r\n") and their boxes from the select-all selection, one box per line (E8 quick run).
 */
class AndroidPdfTextSource @Inject constructor(@ApplicationContext private val context: Context) :
    PdfTextSource {
    // Any other open failure is a damaged file (E-IMP-03).
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun open(uri: URI): PdfOpenResult {
        val androidUri = Uri.parse(uri.toString())
        return try {
            PdfOpenResult.Opened(AndroidPdfTextDocument(androidUri, load(androidUri)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: PdfPasswordException) {
            PdfOpenResult.Failed(PdfOpenError.LOCKED)
        } catch (e: FileNotFoundException) {
            PdfOpenResult.Failed(PdfOpenError.ACCESS_LOST)
        } catch (e: SecurityException) {
            PdfOpenResult.Failed(PdfOpenError.ACCESS_LOST)
        } catch (e: IOException) {
            PdfOpenResult.Failed(PdfOpenError.DAMAGED)
        } catch (e: RuntimeException) {
            PdfOpenResult.Failed(PdfOpenError.DAMAGED)
        }
    }

    private suspend fun load(uri: Uri): PdfDocument =
        SandboxedPdfLoader(context, Dispatchers.IO).openDocument(uri, null)

    /** One open PDF. If the sandboxed service dies, that page fails and the next call reconnects (§4.3). */
    private inner class AndroidPdfTextDocument(private val uri: Uri, private var document: PdfDocument?) :
        PdfTextDocument {
        override val pageCount: Int = checkNotNull(document).pageCount

        @Suppress("TooGenericExceptionCaught", "SwallowedException") // I11: a page that fails fails alone.
        override suspend fun page(index: Int): PageText = try {
            read(document ?: load(uri).also { document = it }, index)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { document?.close() }
            document = null
            PageText(index, 0f, 0f, emptyList(), PageStatus.FAILED)
        }

        private suspend fun read(doc: PdfDocument, index: Int): PageText {
            val info = doc.getPageInfo(index)
            val width = info.width.toFloat()
            val height = info.height.toFloat()
            val content = doc.getPageContent(index)
            val texts = content?.textContents.orEmpty().joinToString("\n") { it.text }
                .split(LINE_BREAK).filter { it.isNotBlank() }
            val lines = LineGeometry.pair(texts, lineBoxes(doc, index), width, height)
            val chars = texts.sumOf { line -> line.count { !it.isWhitespace() } }
            // The render is only needed for a page with almost no text and no image.
            val scan = chars < ScanRules.MAX_SCAN_CHARS && ScanRules.isScan(
                chars,
                content?.imageContents.orEmpty().isNotEmpty() || inked(doc, index, width, height),
            )
            return if (scan) {
                PageText(index, width, height, emptyList(), PageStatus.SCANNED)
            } else {
                PageText(index, width, height, lines, PageStatus.OK)
            }
        }

        /**
         * One box per line from the select-all selection. androidx.pdf marks this call restricted to
         * its own library, and has no public way to get line boxes (E8 quick run: page content has
         * none). The version is pinned exactly and PdfExtractionTest checks the boxes; if a future
         * version breaks the call, lines get stacked boxes ([LineGeometry]) and are still read.
         */
        @SuppressLint("RestrictedApi")
        @Suppress("TooGenericExceptionCaught", "SwallowedException")
        private suspend fun lineBoxes(doc: PdfDocument, index: Int): List<PdfRect> = try {
            doc.getSelectAllSelectionBounds(index)?.selectedContents.orEmpty()
                .flatMap { it.bounds }
                .map { it.toPdfRect() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        } catch (e: LinkageError) {
            emptyList()
        }

        /** Whether a small render of the page has any ink: drawn content with no text means a scan (F01). */
        private suspend fun inked(doc: PdfDocument, index: Int, width: Float, height: Float): Boolean {
            // A page with no width, or very tall, must not ask for an endless bitmap (audit DS-10).
            if (width <= 0f || height <= 0f) return false
            val size = Size(THUMB, (THUMB * height / width).toInt().coerceIn(1, THUMB * MAX_ASPECT))
            val bitmap = doc.getPageBitmapSource(index).use { it.getBitmap(size, null) }
            return try {
                inkRatio(bitmap) > INK_RATIO
            } finally {
                bitmap.recycle()
            }
        }

        override fun close() {
            document?.close()
            document = null
        }
    }

    private fun RectF.toPdfRect() = PdfRect(left, top, right, bottom)

    private fun inkRatio(bitmap: Bitmap): Float {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val ink = pixels.count { p ->
            Color.alpha(p) > OPAQUE_ENOUGH && (Color.red(p) + Color.green(p) + Color.blue(p)) / CHANNELS < PAPER
        }
        return ink.toFloat() / pixels.size
    }

    private companion object {
        val LINE_BREAK = Regex("\r\n|\n|\r")
        const val THUMB = 96
        private const val MAX_ASPECT = 8
        const val INK_RATIO = 0.002f
        const val OPAQUE_ENOUGH = 32
        const val PAPER = 230
        const val CHANNELS = 3
    }
}
