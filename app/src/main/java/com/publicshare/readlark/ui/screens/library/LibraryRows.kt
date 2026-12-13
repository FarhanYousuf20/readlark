// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import android.content.Context
import android.text.format.Formatter
import com.publicshare.readlark.R
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.DocStatus
import com.publicshare.readlark.data.extract.ExtractionStatus
import com.publicshare.readlark.data.extract.PageDao
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.DocumentWithPosition
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.importing.PasteSaver
import com.publicshare.readlark.library.BookDeletion
import com.publicshare.readlark.navigation.BookSheet
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** One library row's facts, before they become words. */
data class RowData(
    val book: DocumentWithPosition,
    val status: DocStatus,
    val missing: Boolean,
    /** Characters of a pasted text (F02 meta line); null for a PDF. */
    val characters: Int?,
)

/**
 * The Library's rows and sheets from the stores (F01, F02), worded for the screen. Last opened
 * first; a book never opened sorts by when it was added, which is its first `lastOpenedAt`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRows @Inject constructor(
    private val library: LibraryDao,
    private val status: ExtractionStatus,
    private val pages: PageDao,
    private val deletion: BookDeletion,
    private val storage: AppStorage,
    @ApplicationContext private val context: Context,
) {
    private val characters = ConcurrentHashMap<String, Int>()

    fun rows(): Flow<List<RowData>> = library.observeLibrary().flatMapLatest { books ->
        if (books.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(books.map { book -> status.of(book.document).map { rowData(book, it) } }) { it.toList() }
        }
    }.flowOn(Dispatchers.IO)

    /** The library's own copy of [doc]: `library/<docSha>.pdf` or `.txt`. */
    fun copy(doc: DocumentEntity): File {
        val ext = if (doc.sourceType == SourceType.PASTE) PasteSaver.EXTENSION else ".pdf"
        return File(storage.libraryDir, doc.docSha + ext)
    }

    private fun rowData(book: DocumentWithPosition, status: DocStatus): RowData {
        val doc = book.document
        val file = copy(doc)
        val missing = doc.fileState == FileState.MISSING || !file.exists()
        // The file may go between the check and the read (a remove): no count, not a crash (UI-14).
        val chars = if (doc.sourceType == SourceType.PASTE && !missing) {
            characters[doc.docSha] ?: runCatching { file.readText().length }.getOrNull()
                ?.also { characters[doc.docSha] = it }
        } else {
            null
        }
        return RowData(book, status, missing, chars)
    }

    fun book(index: Int, data: RowData, playing: String?, now: Clock): LibraryBook {
        val doc = data.book.document
        val cover = if (doc.sourceType == SourceType.PASTE) {
            BookCover.Symbol(AppIcon.ContentPaste, index)
        } else {
            BookCover.Letter(doc.title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '?', index)
        }
        val current = doc.docSha == playing
        val row = LibraryBook(doc.docSha, doc.title, meta(data, current, now), cover, BookRowStatus.New, current)
        return when {
            data.missing -> row.copy(status = problem(R.string.error_imp_05_title), dimmed = true)
            data.status is DocStatus.Reading -> row.copy(
                meta = context.getString(R.string.import_reading_pages),
                status = BookRowStatus.Importing(data.status.extracted.toFloat() / data.status.pageCount) {
                    status.cancel(doc.docSha)
                },
            )
            data.status == DocStatus.ScanOnly -> row.copy(status = problem(R.string.scan_only_book))
            else -> row.copy(status = listening(data))
        }
    }

    private fun problem(message: Int) = BookRowStatus.Problem(context.getString(message), danger = false)

    private fun listening(data: RowData): BookRowStatus {
        val permille = data.book.position?.progressPermille ?: return BookRowStatus.New
        return if (permille >= FINISHED_PERMILLE) {
            BookRowStatus.Finished
        } else {
            BookRowStatus.Listening(permille / PERMILLE_PER_PERCENT)
        }
    }

    /** F02: "{state} · {pages} pages · {relative date}"; pasted text shows characters; never opened says "new". */
    fun meta(data: RowData, playing: Boolean, now: Clock): String {
        val doc = data.book.document
        val finished = (data.book.position?.progressPermille ?: 0) >= FINISHED_PERMILLE
        val state = when {
            playing -> context.getString(R.string.meta_playing)
            finished -> context.getString(R.string.meta_finished)
            doc.sourceType == SourceType.PASTE -> context.getString(R.string.meta_pasted)
            else -> null
        }
        val size = if (data.characters != null) {
            val n = String.format(Locale.getDefault(), "%,d", data.characters)
            context.resources.getQuantityString(R.plurals.meta_characters, data.characters, n)
        } else {
            context.resources.getQuantityString(R.plurals.meta_pages, doc.pageCount, doc.pageCount)
        }
        val opened = data.book.position != null || doc.lastOpenedAt > doc.importedAt
        val date = if (opened) relativeDate(doc.lastOpenedAt, now) else context.getString(R.string.meta_new)
        return listOfNotNull(state, size, date).joinToString(context.getString(R.string.meta_separator))
    }

    /** F02: today, yesterday, n days ago up to 6, then the date (d MMM). */
    fun relativeDate(epochMillis: Long, now: Clock): String {
        val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(day, LocalDate.now(now.withZone(zone)))
        return when {
            days <= 0 -> context.getString(R.string.date_today)
            days == 1L -> context.getString(R.string.date_yesterday)
            days <= MAX_DAYS_AGO ->
                context.resources.getQuantityString(R.plurals.date_days_ago, days.toInt(), days.toInt())
            else -> day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
        }
    }

    /** LB4's heading and Details, and the cache LB5 names. */
    suspend fun sheet(docSha: String, playing: String?, now: Clock): BookSheet? {
        val book = library.withPosition(docSha) ?: return null
        val doc = book.document
        val data = rowData(book, DocStatus.Ready)
        val sizes = deletion.size(docSha)
        val row = book(0, data, playing, now)
        val details = buildList {
            add(context.getString(R.string.book_details_pages) to doc.pageCount.toString())
            if (doc.sourceType == SourceType.PDF) {
                val found = pages.pagesWithText(docSha, PIPELINE_VERSION)
                add(context.getString(R.string.book_details_text_found) to
                    context.getString(R.string.book_details_text_found_value, found, doc.pageCount))
            }
            add(context.getString(R.string.book_details_size) to Formatter.formatShortFileSize(context, sizes.copy))
            add(context.getString(R.string.book_details_cache) to Formatter.formatShortFileSize(context, sizes.cache))
            add(context.getString(R.string.book_details_added) to added(doc.importedAt))
        }
        return BookSheet(
            BookActionsUiState(docSha, doc.title, row.meta, row.cover),
            BookDetailsUiState(doc.title, details),
            megabytes(sizes.cache),
        )
    }

    private fun added(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))

    companion object {
        private const val FINISHED_PERMILLE = 1000
        private const val PERMILLE_PER_PERCENT = 10
        private const val MAX_DAYS_AGO = 6
        private const val MB = 1024L * 1024

        /** Whole megabytes, rounded to nearest (F02 dialog and snackbar). */
        fun megabytes(bytes: Long): Int = ((bytes + MB / 2) / MB).toInt()
    }
}
