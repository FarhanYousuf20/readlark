// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import java.net.URI

/**
 * A [PdfTextSource] serving [SampleBook]s by URI. A URI it does not know opens as
 * [PdfOpenError.ACCESS_LOST], like a file whose permission is gone. Records what was opened and
 * which pages were read, so tests can check that pages load lazily.
 */
class FakePdfSource(books: Map<URI, SampleBook>) : PdfTextSource {
    private val books = books.toMap()
    private val _pagesRead = mutableListOf<Pair<URI, Int>>()
    val pagesRead: List<Pair<URI, Int>> get() = synchronized(_pagesRead) { _pagesRead.toList() }
    var opened = 0
        private set
    var openDocuments = 0
        private set

    override suspend fun open(uri: URI): PdfOpenResult {
        opened++
        val book = books[uri]
        val error = if (book == null) PdfOpenError.ACCESS_LOST else book.openError
        if (error != null || book == null) return PdfOpenResult.Failed(error ?: PdfOpenError.ACCESS_LOST)
        openDocuments++
        return PdfOpenResult.Opened(Document(uri, book.pages))
    }

    private inner class Document(private val uri: URI, private val pages: List<PageText>) : PdfTextDocument {
        private var closed = false
        override val pageCount: Int get() = pages.size

        override suspend fun page(index: Int): PageText {
            check(!closed) { "page() after close" }
            require(index in pages.indices) { "no page $index" }
            synchronized(_pagesRead) { _pagesRead += uri to index }
            return pages[index]
        }

        override fun close() {
            if (!closed) openDocuments--
            closed = true
        }
    }

    companion object {
        /** A source serving every sample book at `sample:<name>`. */
        fun withSamples(): FakePdfSource = FakePdfSource(SampleBooks.all.associateBy { it.uri })
    }
}
