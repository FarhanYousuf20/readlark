// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.net.Uri
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.ui.components.AppIcon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Turns a share into what the user sees (F01, F11, SY4): a PDF is imported and opens in the
 * Reader; text opens Paste; anything else shows E-IMP-01. The import runs in [scope], which
 * outlives the activity, so rotating the phone does not cancel a copy.
 */
class IncomingShareHandler(
    private val importer: PdfImporter,
    private val pasteDraft: PasteDraft,
    private val scope: CoroutineScope,
    private val appEvents: AppEvents = AppEvents(),
    private val samples: SampleBook? = null,
) {
    /** Collected by the navigation host; events wait here while no activity is showing. */
    val events: Flow<AppEvent> get() = appEvents.events

    /** F11 "Try the sample": the bundled sample, imported like any book, then opened. */
    fun importSample() {
        val sample = samples ?: return
        scope.launch {
            val staged = sample.file() ?: return@launch
            try {
                import(Uri.fromFile(staged), retry = ::importSample) // audit DS-24: Try again stages it afresh
            } finally {
                staged.delete() // the import made the app's own copy; the staging file is not kept (I9)
            }
        }
    }

    /** A PDF chosen in the system file picker (F01 Picking): the same import as a share. */
    fun importPicked(uri: Uri) = handle(IncomingShare.File(uri))

    fun handle(share: IncomingShare) {
        when (share) {
            is IncomingShare.File -> scope.launch { import(share.uri) }
            is IncomingShare.Text -> {
                pasteDraft.put(share.text)
                send(AppEvent.Open(Route.Paste))
            }
            IncomingShare.Unsupported -> send(AppEvent.Snackbar(R.string.error_imp_01))
        }
    }

    /** [retry] is what "Try again" does: the same import, unless the file was only staged for it. */
    private suspend fun import(uri: Uri, retry: () -> Unit = { scope.launch { import(uri) } }) {
        when (val outcome = importer.importPdf(uri)) {
            is ImportOutcome.Imported -> {
                send(AppEvent.Open(Route.Reader(outcome.docSha)))
                if (outcome.alreadyInLibrary && !outcome.restored) {
                    send(AppEvent.Snackbar(R.string.import_already_in_library))
                }
            }
            ImportOutcome.NotPdf -> send(AppEvent.Snackbar(R.string.error_imp_01))
            ImportOutcome.Unreadable -> send(
                AppEvent.Snackbar(R.string.error_imp_03, R.string.action_try_again) { retry() },
            )
            ImportOutcome.Locked -> send(
                AppEvent.Dialog(
                    R.string.error_imp_02_title,
                    R.string.error_imp_02,
                    R.string.action_ok,
                    icon = AppIcon.Lock,
                    code = "E-IMP-02",
                ) {},
            )
            ImportOutcome.Cancelled -> Unit
            ImportOutcome.NoSpace -> send(
                AppEvent.Dialog(
                    R.string.error_sto_02_title,
                    R.string.error_sto_02,
                    R.string.action_open_storage,
                    dismiss = R.string.action_not_now,
                    code = "E-STO-02",
                ) { send(AppEvent.Open(Route.Storage)) },
            )
        }
    }

    private fun send(event: AppEvent) = appEvents.send(event)
}
