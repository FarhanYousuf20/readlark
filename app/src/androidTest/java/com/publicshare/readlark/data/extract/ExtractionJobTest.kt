// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.publicshare.readlark.data.AppStorage
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * F01's extraction job end to end with the app's real WorkManager set-up: ReadlarkApp's factory,
 * the system job service (not exported, A5 AT-04) and the real database. Asking twice for the same
 * document runs one job.
 */
@RunWith(AndroidJUnit4::class)
class ExtractionJobTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun theJobRunsOnceAndExtractsTheBook() = runBlocking {
        val docSha = "job-test"
        val pdf = File(AppStorage(context).libraryDir, "$docSha.pdf").also { TestPdfs.text(it, pages = 6, lines = 4) }
        val scheduler = ExtractionScheduler(context)
        try {
            scheduler.enqueue(docSha)
            scheduler.enqueue(docSha)
            val done = withTimeout(JOB_TIMEOUT_MS) {
                scheduler.observe(docSha).filterNotNull().first { it.state.isFinished }
            }
            assertEquals(WorkInfo.State.SUCCEEDED, done.state)
            assertEquals(6, done.outputData.getInt(ExtractionWorker.PAGES, -1))
            val jobs = WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork(ExtractionScheduler.name(docSha)).get()
            assertEquals(1, jobs.size)
        } finally {
            WorkManager.getInstance(context).pruneWork()
            pdf.delete()
        }
    }

    private companion object {
        const val JOB_TIMEOUT_MS = 60_000L
    }
}
