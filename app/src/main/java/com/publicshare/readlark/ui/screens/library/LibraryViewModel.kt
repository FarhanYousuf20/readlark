// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.label
import com.publicshare.readlark.voice.VoiceNow
import kotlinx.coroutines.flow.onStart
import com.publicshare.readlark.data.extract.DocStatus
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.R
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.importing.ActiveImport
import com.publicshare.readlark.importing.ImportTitles
import com.publicshare.readlark.importing.ImportTracker
import com.publicshare.readlark.importing.IncomingShareHandler
import com.publicshare.readlark.library.BookDeletion
import com.publicshare.readlark.library.BookRemover
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.BookSheet
import com.publicshare.readlark.navigation.LibraryEffect
import com.publicshare.readlark.navigation.LibraryModel
import com.publicshare.readlark.nowplaying.NowPlayingSource
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.util.Collections
import javax.inject.Inject

/** The parts of the Library that act on books: open, remove, and the clock and stores they need. */
@Suppress("LongParameterList") // a holder: what the Library's actions draw on, all injected
class LibraryActionsDeps @Inject constructor(
    val library: LibraryDao,
    val deletion: BookDeletion,
    val remover: BookRemover,
    val events: AppEvents,
    val clock: Clock,
    val donation: DonationCardSource,
    val voice: VoiceNow,
)

/**
 * LB1, LB2, LB4 and LB5 (F01, F02): the books, last read first, with imports still copying on top
 * ("Adding…"); opening a book whose copy is gone reports E-IMP-05; Remove stops the book if it is
 * playing, then removes it with everything it cached.
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val rows: LibraryRows,
    tracker: ImportTracker,
    private val shares: IncomingShareHandler,
    private val player: NowPlayingSource,
    private val deps: LibraryActionsDeps,
    @ApplicationContext private val context: Context,
) : ViewModel(), LibraryModel {
    private val _effects = Channel<LibraryEffect>(Channel.BUFFERED)
    override val effects: Flow<LibraryEffect> = _effects.receiveAsFlow()
    private val removing = Collections.synchronizedSet(mutableSetOf<String>())

    override val state: StateFlow<LibraryUiState> =
        combine(
            rows.rows(),
            tracker.active,
            player.nowPlaying,
            deps.donation.visible,
            deps.voice.kind().onStart { emit(VoiceKind.Phone) },
        ) { data, active, playing, card, voice ->
            LibraryUiState(
                books = active.map(::copyingRow) +
                    data.mapIndexed { i, row -> rows.book(i, row, playing?.docSha, deps.clock) },
                voiceName = context.getString(voice.label), // the voice in use, not always the phone's (UI-08)
                donationCard = card,
                firstImport = firstImportOf(data),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), LibraryUiState(loading = true))

    override fun onPicked(uri: Uri) = shares.importPicked(uri)

    /** SH5 "Support the project": the page in the browser, and the card never comes back. */
    override fun onSupport() {
        deps.donation.support()
        onNoThanks()
    }

    override fun onNoThanks() {
        viewModelScope.launch { deps.donation.dismiss() }
    }

    override fun onTrySample() = shares.importSample()

    override fun onOpen(docSha: String) {
        viewModelScope.launch {
            val doc = deps.library.get(docSha) ?: return@launch
            val present = withContext(Dispatchers.IO) { rows.copy(doc).exists() }
            if (present) {
                deps.library.markOpened(docSha, deps.clock.millis())
                _effects.send(LibraryEffect.OpenReader(docSha))
            } else {
                deps.library.setFileState(docSha, FileState.MISSING)
                _effects.send(LibraryEffect.FileMissing(docSha))
            }
        }
    }

    override suspend fun sheet(docSha: String): BookSheet? =
        withContext(Dispatchers.IO) { rows.sheet(docSha, player.nowPlaying.value?.docSha, deps.clock) }

    override fun onRemove(docSha: String) {
        if (!removing.add(docSha)) return // F02: a second tap on Remove is ignored
        viewModelScope.launch {
            // A remove that fails (the database or WorkManager refusing) leaves the book, not a crash,
            // and Remove works again (audit UI-16).
            try {
                if (player.nowPlaying.value?.docSha == docSha) player.stop() // F02-AT03: stop first
                val freed = withContext(Dispatchers.IO) { deps.deletion.size(docSha).total }
                runCatching { deps.remover.remove(docSha) }.onSuccess {
                    val mb = LibraryRows.megabytes(freed)
                    deps.events.send(AppEvent.Snackbar(R.string.removed_book, args = listOf(mb)))
                }
            } finally {
                removing.remove(docSha)
            }
        }
    }

    override fun onRename(docSha: String, title: String) {
        val clean = title.trim()
        if (!isValidTitle(clean)) return
        viewModelScope.launch { deps.library.rename(docSha, clean) }
    }

    private fun copyingRow(active: ActiveImport) = LibraryBook(
        docSha = "importing-${active.id}",
        title = ImportTitles.pdf(null, active.name).ifEmpty { context.getString(R.string.import_untitled) },
        meta = context.getString(R.string.import_adding),
        cover = BookCover.Symbol(AppIcon.Add, 0),
        status = BookRowStatus.Importing(null, active.cancel),
    )

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}

/**
 * F11 step 3: the first book on its own, never opened yet. While its first pages are read, the banner
 * says the Reader opens by itself; if it is a scan, the banner offers the sample (F11-AT07).
 */
internal fun firstImportOf(rows: List<RowData>): FirstImport? {
    val only = rows.singleOrNull()?.takeIf { it.book.position == null } ?: return null
    return when (only.status) {
        is DocStatus.Reading -> FirstImport.Reading
        DocStatus.ScanOnly -> FirstImport.Scan
        DocStatus.Ready -> null
    }
}
