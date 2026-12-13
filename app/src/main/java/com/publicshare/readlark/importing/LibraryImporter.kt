// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.net.Uri
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/** The title of a PDF with no usable metadata title or file name (drafted copy). */
fun interface UntitledName {
    operator fun invoke(): String
}

/** Starts a document's extraction (F01 "Reading pages…"). */
fun interface ExtractionStarter {
    fun start(docSha: String)
}

/** F01 title of a new PDF: its metadata Title, else its file name, else "Untitled PDF". */
class BookTitles @Inject constructor(private val metadata: PdfTitleReader, private val untitled: UntitledName) {
    suspend fun of(file: File, fileName: String?): String =
        ImportTitles.pdf(metadata.title(file), fileName).ifEmpty { untitled() }
}

/** Adds a new book's row and starts its extraction; restores an existing book's file state. */
class NewBooks @Inject constructor(
    private val library: LibraryDao,
    private val extraction: ExtractionStarter,
    private val clock: Clock,
) {
    /**
     * Whether [docSha] is already a book; a book whose file was missing is marked present again,
     * since its copy was just made (F02-AT04: same bytes, same book, same position).
     */
    suspend fun existing(docSha: String): Existing {
        val state = library.get(docSha)?.fileState
        if (state != null && state != FileState.PRESENT) {
            library.setFileState(docSha, FileState.PRESENT)
            extraction.start(docSha) // audit DS-19: a restore brings no extracted text back (I9)
        }
        return when (state) {
            null -> Existing.NONE
            FileState.PRESENT -> Existing.PRESENT
            else -> Existing.RESTORED
        }
    }

    enum class Existing { NONE, PRESENT, RESTORED }

    suspend fun add(docSha: String, file: File, pages: Int, title: String) {
        val now = clock.millis()
        library.insert(
            DocumentEntity(
                docSha = docSha,
                title = title,
                sourceType = SourceType.PDF,
                pageCount = pages,
                byteSize = file.length(),
                fileState = FileState.PRESENT,
                linkedUri = null,
                importedAt = now,
                lastOpenedAt = now,
            ),
        )
        extraction.start(docSha)
    }
}

/**
 * F01 import of a picked or shared PDF: copy it into `library/<docSha>.pdf` while hashing (the
 * hash is its identity, U27), refuse what is not a PDF, locked, damaged or over the limits, then
 * add the library row and start extraction. The same file twice is one book: the second import
 * opens it with "Already in your library". Nothing about the file is logged (CLAUDE.md 3).
 */
class LibraryImporter @Inject constructor(
    private val content: ContentReader,
    private val storage: AppStorage,
    private val source: PdfTextSource,
    private val titles: BookTitles,
    private val books: NewBooks,
    private val tracker: ImportTracker,
) : PdfImporter {
    override suspend fun importPdf(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        val name = content.displayName(uri)
        val cancelled = AtomicBoolean(false)
        val tracked = tracker.start(name) { cancelled.set(true) }
        try {
            when (val copy = copy(uri, cancelled::get)) {
                is PdfCopy.Result.Copied -> afterCopy(copy, name, cancelled::get)
                PdfCopy.Result.NotPdf -> ImportOutcome.NotPdf
                PdfCopy.Result.TooLarge -> ImportOutcome.Unreadable
                PdfCopy.Result.NoSpace -> ImportOutcome.NoSpace
                PdfCopy.Result.Cancelled -> ImportOutcome.Cancelled
                null -> ImportOutcome.Unreadable
            }
        } finally {
            tracker.finish(tracked)
        }
    }

    @Suppress("SwallowedException") // A file we cannot read is E-IMP-03; no details are kept.
    private fun copy(uri: Uri, cancelled: () -> Boolean): PdfCopy.Result? = try {
        val budget = PdfCopy.Budget(storage::freeBytes, cancelled = cancelled)
        content.open(uri)?.use { PdfCopy.copy(it, storage.libraryDir, content.size(uri), budget) }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    }

    private suspend fun afterCopy(copy: PdfCopy.Result.Copied, name: String?, cancelled: () -> Boolean): ImportOutcome {
        val existing = books.existing(copy.docSha)
        if (existing != NewBooks.Existing.NONE) {
            return ImportOutcome.Imported(copy.docSha, true, restored = existing == NewBooks.Existing.RESTORED)
        }
        // Until the row exists, the copy is ours to remove on any way out (refused, cancelled, failed).
        var outcome: ImportOutcome = ImportOutcome.Cancelled
        try {
            outcome = when (val check = openCheck(copy.file)) {
                is Check.Refused -> check.outcome
                is Check.Pages -> if (cancelled()) {
                    ImportOutcome.Cancelled
                } else {
                    books.add(copy.docSha, copy.file, check.count, titles.of(copy.file, name))
                    ImportOutcome.Imported(copy.docSha, alreadyInLibrary = false)
                }
            }
        } finally {
            // A file that was already there may be another import's, about to become a book (DS-18).
            if (outcome !is ImportOutcome.Imported && !copy.existed) copy.file.delete()
        }
        return outcome
    }

    private sealed interface Check {
        data class Pages(val count: Int) : Check

        data class Refused(val outcome: ImportOutcome) : Check
    }

    /** Opens the copy once: a password, a damaged file or too many pages refuse it (F01, A5 T-02). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // Any failure to open is E-IMP-03.
    private suspend fun openCheck(file: File): Check = try {
        when (val opened = source.open(file.toURI())) {
            is PdfOpenResult.Failed ->
                Check.Refused(
                    if (opened.error == PdfOpenError.LOCKED) ImportOutcome.Locked else ImportOutcome.Unreadable,
                )
            is PdfOpenResult.Opened -> opened.document.use { pages(it.pageCount) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Check.Refused(ImportOutcome.Unreadable)
    }

    private fun pages(count: Int): Check =
        if (count in 1..MAX_PAGES) Check.Pages(count) else Check.Refused(ImportOutcome.Unreadable)

    companion object {
        /** [A] F01 size limit, A5 T-02: larger is E-IMP-03 ("too large"). */
        const val MAX_PAGES = 20_000
    }
}

/** F01 title rules. */
object ImportTitles {
    private const val MIN_TITLE = 3
    private const val MAX_TITLE = 120

    /** PDF metadata Title if 3 to 120 characters, else the file name without extension. */
    fun pdf(metadataTitle: String?, fileName: String?): String {
        val meta = metadataTitle?.trim()?.replace(Regex("\\s+"), " ")
        if (meta != null && meta.length in MIN_TITLE..MAX_TITLE) return meta
        val base = fileName?.trim()?.substringBeforeLast('.')?.trim()
        return base?.takeIf { it.isNotEmpty() } ?: fileName?.trim().orEmpty()
    }
}
