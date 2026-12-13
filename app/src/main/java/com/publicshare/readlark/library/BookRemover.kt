// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.library

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.ExtractDao
import com.publicshare.readlark.data.extract.ExtractionScheduler
import com.publicshare.readlark.data.extract.PageDao
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.importing.PasteSaver
import com.publicshare.readlark.playback.DocumentAudio
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * F02 Remove, as A6 §4 lists it: the library row and its position, the extracted pages, units and
 * chapters, every segment of the docSha, and the library's own copy. No persisted URI grant exists
 * to release (F01: always copy). Every step is safe to repeat, so a job resumed after process
 * death (F02-AT06) finishes the work.
 */
class BookDeletion @Inject constructor(
    private val library: LibraryDao,
    private val pages: PageDao,
    private val extract: ExtractDao,
    private val audio: DocumentAudio,
    private val storage: AppStorage,
) {
    /** Deletes everything for [docSha]; returns the bytes of files freed. */
    suspend fun delete(docSha: String): Long {
        library.delete(docSha) // first: the row is gone even if the rest waits for a restart
        pages.deletePages(docSha)
        extract.deleteUnits(docSha)
        extract.deleteChapters(docSha)
        var freed = audio.remove(docSha)
        copies(docSha).forEach { file ->
            freed += file.length()
            file.delete()
        }
        return freed
    }

    /**
     * The remove job's delete, for a remove asked for at [removedAt]. A book imported again since then
     * (the same file, before the job ran) is a new book and keeps its files (audit DS-04); a row from
     * before is a remove a kill cut short, and goes.
     */
    suspend fun deleteRemoved(docSha: String, removedAt: Long): Long =
        if ((library.get(docSha)?.importedAt ?: Long.MIN_VALUE) > removedAt) 0L else delete(docSha)

    /** Bytes [delete] would free: the copy and the listening cache (F02 dialog and snackbar). */
    suspend fun size(docSha: String): Sizes =
        Sizes(copy = copies(docSha).sumOf { it.length() }, cache = audio.cacheBytes(docSha))

    private fun copies(docSha: String): List<File> =
        listOf("$docSha.pdf", "$docSha${PasteSaver.EXTENSION}")
            .map { File(storage.libraryDir, it) }
            .filter { it.exists() }

    data class Sizes(val copy: Long, val cache: Long) {
        val total: Long get() = copy + cache
    }
}

/**
 * Starts a removal: the job is queued first (so a kill cannot lose it), then the row goes at
 * once, so the book disappears from the Library before its files are freed. Extraction of the
 * book stops.
 */
@Singleton
class BookRemover @Inject constructor(
    @ApplicationContext private val context: Context,
    private val library: LibraryDao,
    private val extraction: ExtractionScheduler,
) {
    suspend fun remove(docSha: String) {
        extraction.cancel(docSha)
        val request = OneTimeWorkRequestBuilder<RemoveWorker>()
            .setInputData(workDataOf(RemoveWorker.DOC to docSha, RemoveWorker.AT to System.currentTimeMillis()))
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(docSha), ExistingWorkPolicy.KEEP, request)
        library.delete(docSha)
    }

    companion object {
        const val TAG = "remove-book"

        fun name(docSha: String) = "remove-$docSha"
    }
}

/** The removal job (F02 "Process death during remove"). Output: bytes freed; never a title or path. */
class RemoveWorker(
    context: Context,
    params: WorkerParameters,
    private val deletion: BookDeletion,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val docSha = inputData.getString(DOC) ?: return Result.failure()
        val freed = deletion.deleteRemoved(docSha, inputData.getLong(AT, Long.MAX_VALUE))
        return Result.success(workDataOf(FREED to freed))
    }

    companion object {
        const val DOC = "docSha"
        const val AT = "removedAt"
        const val FREED = "freedBytes"
    }
}
