// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.net.Uri
import android.os.SystemClock
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import javax.inject.Inject

/**
 * F10 `import_result`: how each import ended and how long it took, in the private ring log. Only
 * the outcome and the time: never the file's name, title or place (CLAUDE.md 3).
 */
class LoggedImporter @Inject constructor(
    private val importer: LibraryImporter,
    private val log: DiagnosticsLog,
) : PdfImporter {
    override suspend fun importPdf(uri: Uri): ImportOutcome {
        val started = SystemClock.elapsedRealtime()
        val outcome = importer.importPdf(uri)
        val result = when (outcome) {
            is ImportOutcome.Imported -> if (outcome.alreadyInLibrary) "already" else "imported"
            else -> outcome::class.simpleName.orEmpty().lowercase()
        }
        log.log("import_result", "result" to result, "ms" to SystemClock.elapsedRealtime() - started)
        return outcome
    }
}
