// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.pages

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.pdf.PdfDocument
import androidx.pdf.SandboxedPdfLoader
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.dev.DevOverrides
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The Reader's page images (F07 page view): rendered by androidx.pdf in its sandboxed service, so
 * the PDF is parsed outside the app's process (A5 T-01), off the main thread, a few at a time.
 * Renders down to API 28 (§4.1). A failed render, out of memory included, is null: the page shows
 * its error and Try again, and the audio, which comes from the text index, goes on (I11). One per
 * open Reader; [close] when it goes.
 */
class PageImages(
    private val context: Context,
    private val storage: AppStorage,
    private val overrides: DevOverrides,
    private val docSha: String,
) {
    private val lock = Mutex()
    private var document: PdfDocument? = null

    @Volatile private var closed = false
    // Never recycle() a page dropped from here: the pager may still be drawing it (a neighbour page),
    // and drawing a recycled bitmap crashes (found on API 28 by F04-AT06). Since Android 8 a bitmap's
    // pixels are on the Java heap, so dropping the reference is enough; the GC frees it once unseen.
    private val cache = LruCache<Pair<Int, Int>, Bitmap>(KEPT)

    /** Page [index] at [widthPx] wide, its height from the page's own shape; null if it could not be drawn. */
    // Any render failure, a native one included, is a page error with Try again (I11); no book data is logged.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun render(index: Int, widthPx: Int): Bitmap? = lock.withLock {
        if (widthPx <= 0) return@withLock null // not laid out yet: nothing to draw (audit UI-24)
        cache.get(index to widthPx)?.let { return@withLock it }
        if (overrides.state.value.failPageRenders) return@withLock null // debug: F07-AT08
        try {
            withContext(Dispatchers.IO) {
                val doc = document ?: open().also { opened ->
                    // Closed while it opened: not kept, or it would stay open for good (audit DS-06).
                    if (closed) opened.close().also { throw IOException("closed") }
                    document = opened
                }
                val info = doc.getPageInfo(index)
                val size = fitted(widthPx, info.width, info.height)
                doc.getPageBitmapSource(index).use { it.getBitmap(size, null) }
            }.also { cache.put(index to widthPx, it) }
        } catch (e: OutOfMemoryError) {
            cache.evictAll() // F07: out of memory drops the render cache; the page shows its error
            null
        } catch (e: CancellationException) {
            throw e // the page scrolled away: not an error (audit DS-06)
        } catch (e: Exception) {
            // The sandboxed renderer may have died (I11): open afresh on Try again.
            runCatching { document?.close() }
            document = null
            null
        }
    }

    /**
     * The page at [widthPx] wide in its own shape, scaled down evenly if that would pass [MAX_PIXELS]:
     * a very tall page (a receipt, a web page saved as one sheet) at full width could pass the 100 MB a
     * canvas will draw, which crashes when drawn (crash and ANR audit, 9 Dec 2026). The page view still
     * fills the width; such a page is only softer.
     */
    private fun fitted(widthPx: Int, pageWidth: Int, pageHeight: Int): Size {
        val height = (widthPx.toLong() * pageHeight / maxOf(1, pageWidth)).coerceAtLeast(1)
        val pixels = widthPx.toLong() * height
        if (pixels <= MAX_PIXELS) return Size(widthPx, height.toInt())
        val scale = kotlin.math.sqrt(MAX_PIXELS.toDouble() / pixels)
        return Size((widthPx * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }

    private suspend fun open(): PdfDocument {
        val file = File(storage.libraryDir, "$docSha.pdf")
        if (!file.isFile) throw IOException("no copy")
        return SandboxedPdfLoader(context, Dispatchers.IO).openDocument(Uri.fromFile(file), null)
    }

    fun close() {
        closed = true
        cache.evictAll()
        runCatching { document?.close() }
        document = null
    }

    private companion object {
        /** F07: 2 pages ahead and 1 behind, plus the one on screen. */
        const val KEPT = 4

        /** 25 megapixels, 100 MB at 4 bytes each: the most a canvas draws, with the page view's own margin. */
        const val MAX_PIXELS = 25_000_000L
    }
}
