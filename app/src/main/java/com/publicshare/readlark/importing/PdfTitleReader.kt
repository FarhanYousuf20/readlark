// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import com.publicshare.readlark.R
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject

/** A PDF's metadata Title (F01), if it has one. */
fun interface PdfTitleReader {
    suspend fun title(file: File): String?
}

/**
 * Reads the Title through PdfBox in the isolated `:pdf` process on every phone: androidx.pdf has no
 * metadata call. Bounded, so a slow or broken file only costs the fallback to the file name.
 */
class PdfBoxTitleReader @Inject constructor(private val pdfBox: PdfBoxTextSource) : PdfTitleReader {
    override suspend fun title(file: File): String? = withTimeoutOrNull(TITLE_TIMEOUT_MS) { pdfBox.title(file.toURI()) }

    private companion object {
        /** [A, new] How long the import waits for the metadata title. */
        const val TITLE_TIMEOUT_MS = 1_500L
    }
}

class ResourceUntitledName @Inject constructor(@ApplicationContext private val context: Context) : UntitledName {
    override fun invoke(): String = context.getString(R.string.import_untitled)
}
