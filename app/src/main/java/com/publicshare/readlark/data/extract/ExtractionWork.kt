// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.library.BookDeletion
import com.publicshare.readlark.library.RemoveWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Runs a document's extraction as a WorkManager job keyed by its docSha (F01 edge case "process
 * death while reading pages"): after a kill, WorkManager runs it again and it resumes from the
 * pages already stored. One job per document; asking again while it runs changes nothing.
 * Synthesis and playback never run here (A1 ADR 07: those are the media foreground service).
 */
@Singleton
class ExtractionScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * Extracts [docSha] from [startPage] on. With [reorder] a running job is replaced so [startPage]
     * comes first (F03: a seek into text not extracted yet); the new job skips every page already
     * stored, so nothing is done twice.
     */
    fun enqueue(docSha: String, startPage: Int = 0, reorder: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<ExtractionWorker>()
            .setInputData(workDataOf(ExtractionWorker.DOC to docSha, ExtractionWorker.START to startPage))
            .addTag(TAG)
            .build()
        val policy = if (reorder) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(name(docSha), policy, request)
    }

    fun observe(docSha: String): Flow<WorkInfo?> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(name(docSha)).map { it.firstOrNull() }

    fun cancel(docSha: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(docSha))
    }

    companion object {
        const val TAG = "extraction"

        fun name(docSha: String) = "extract-$docSha"
    }
}

/** The job: extracts `library/<docSha>.pdf` into extract.db. Output carries counts only, never text. */
class ExtractionWorker(
    context: Context,
    params: WorkerParameters,
    private val extractor: DocumentExtractor,
    private val storage: AppStorage,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val docSha = inputData.getString(DOC) ?: return Result.failure()
        val file = File(storage.libraryDir, "$docSha.pdf")
        val outcome = extractor.extract(docSha, file.toURI(), inputData.getInt(START, 0)) { progress ->
            setProgress(
                workDataOf(
                    PAGES to progress.pageCount,
                    EXTRACTED to progress.extracted,
                    READY to progress.ready,
                    SCAN_ONLY to progress.scanOnly,
                ),
            )
        }
        return when (outcome) {
            is ExtractionOutcome.Done -> Result.success(
                workDataOf(PAGES to outcome.pageCount, SCAN_ONLY to outcome.scanOnly, FAILED to outcome.failedPages),
            )
            is ExtractionOutcome.OpenFailed -> Result.failure(workDataOf(ERROR to outcome.error.name))
        }
    }

    companion object {
        const val DOC = "docSha"
        const val START = "startPage"
        const val PAGES = "pageCount"
        const val EXTRACTED = "extracted"
        const val READY = "ready"
        const val SCAN_ONLY = "scanOnly"
        const val FAILED = "failedPages"
        const val ERROR = "error"
    }
}

/** Builds the app's workers with their dependencies (WorkManager is set up in `ReadlarkApp`). */
class ReadlarkWorkerFactory @Inject constructor(
    private val extractor: Provider<DocumentExtractor>,
    private val storage: Provider<AppStorage>,
    private val deletion: Provider<BookDeletion>,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        ExtractionWorker::class.java.name ->
            ExtractionWorker(appContext, workerParameters, extractor.get(), storage.get())
        RemoveWorker::class.java.name -> RemoveWorker(appContext, workerParameters, deletion.get())
        else -> null
    }
}
