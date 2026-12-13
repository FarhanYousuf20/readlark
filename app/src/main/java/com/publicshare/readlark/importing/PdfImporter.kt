// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.net.Uri
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.publicshare.readlark.data.extract.ExtractionScheduler
import javax.inject.Inject

/** The result of bringing a file into the library, as the user sees it (A4 error codes). */
sealed interface ImportOutcome {
    /** [restored]: the book was there with its file missing, and this copy brought it back (F02). */
    data class Imported(val docSha: String, val alreadyInLibrary: Boolean, val restored: Boolean = false) :
        ImportOutcome

    /** E-IMP-01 */
    data object NotPdf : ImportOutcome

    /** E-IMP-03: unreadable, revoked or over the size limit. */
    data object Unreadable : ImportOutcome

    /** E-STO-02 */
    data object NoSpace : ImportOutcome

    /** E-IMP-02: the PDF needs a password; nothing is kept (F01-AT06). */
    data object Locked : ImportOutcome

    /** The user cancelled the copy; nothing is kept and nothing is said. */
    data object Cancelled : ImportOutcome
}

/** Brings a shared or picked file into the library ([LibraryImporter]). */
fun interface PdfImporter {
    suspend fun importPdf(uri: Uri): ImportOutcome
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ImportModule {
    @Binds
    abstract fun pdfImporter(impl: LoggedImporter): PdfImporter

    @Binds
    abstract fun contentReader(impl: AndroidContentReader): ContentReader

    @Binds
    abstract fun titleReader(impl: PdfBoxTitleReader): PdfTitleReader

    @Binds
    abstract fun extractionStarter(impl: ScheduledExtraction): ExtractionStarter

    @Binds
    abstract fun untitledName(impl: ResourceUntitledName): UntitledName
}

/** Starts extraction as the WorkManager job of P4-03. */
class ScheduledExtraction @Inject constructor(private val scheduler: ExtractionScheduler) : ExtractionStarter {
    override fun start(docSha: String) = scheduler.enqueue(docSha)
}
