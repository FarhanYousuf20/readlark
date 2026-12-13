// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import com.publicshare.readlark.data.extract.ExtractionStatus
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.publicshare.readlark.R
import com.publicshare.readlark.data.library.BookPrefsDao
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.PositionDao
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.data.settings.ReadingMode
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.navigation.ReaderTextModel
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.playback.BookText
import com.publicshare.readlark.playback.BookUnits
import com.publicshare.readlark.playback.LoadResult
import com.publicshare.readlark.playback.SavedPlace
import com.publicshare.readlark.playback.UserCommand
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.voice.VoiceCheck
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the Reader's text side reads and who it tells (grouped, as the Reader's deps are). */
class ReaderTextDeps @Inject constructor(
    val library: LibraryDao,
    val positions: PositionDao,
    val settings: SettingsStore,
    val bookText: BookText,
    val voices: VoiceCheck,
    val prefs: BookPrefsDao,
)

/**
 * The Reader's book text (F07, P4-10a). The content is exactly the spoken units, loaded part by
 * part from the one holding the saved place, then onwards, then backwards (§4.3), and never
 * re-orders extraction (playback does that). The current sentence is the one the player reads,
 * else the saved one (F07 Paused). A tap plays from a sentence: that is the listener's command (I5).
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the book's status follows the book
@HiltViewModel
class ReaderTextViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val deps: ReaderTextDeps,
    private val player: PlayerConnection,
    @ApplicationContext private val context: Context,
    status: ExtractionStatus,
) : ViewModel(), ReaderTextModel {
    private val docSha = saved.toRoute<Route.Reader>().docSha
    private val doc = deps.library.observeLibrary()
        .map { rows -> rows.firstOrNull { it.document.docSha == docSha }?.document }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _content = MutableStateFlow(ReaderContent.EMPTY)
    override val content: StateFlow<ReaderContent> = _content

    override val view: StateFlow<ReaderView> = combine(doc, deps.settings.settings) { d, s ->
        // A paste has no PDF page: always the Text view.
        val text = d?.sourceType == SourceType.PASTE || (d?.readingMode ?: s.readingMode) == ReadingMode.REFLOW
        if (text) ReaderView.Text else ReaderView.Page
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ReaderView.Page)

    /** E-IMP-04: the text view shows the scan-only empty state instead of text (F07). */
    private val scanOnly = doc.flatMapLatest { d -> d?.let(status::of) ?: flowOf(null) }
        .map { !ReaderScan.playable(it) }

    /** This book's sentence place, only when it changes: not twice a second while playing (audit UI-10). */
    private val playingHere = player.state
        .map { s -> s?.takeIf { it.docSha == docSha }?.let { SentencePlace(it.page, it.charStart) } }
        .distinctUntilChanged()

    override val text: StateFlow<ReaderTextState?> = combine(
        _content,
        playingHere,
        deps.positions.observe(docSha),
        deps.settings.settings,
        scanOnly,
    ) { content, here, position, settings, scan ->
        val place = when {
            here != null -> here
            position != null -> SentencePlace(position.page, position.charOffset)
            else -> null
        }
        ReaderTextState(content.blocks, place?.let(content::idAt), settings.reflowFontSp, scanOnly = scan)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { load(doc.filterNotNull().first()) }
    }

    private suspend fun load(book: DocumentEntity) {
        val startPage = deps.positions.get(docSha)?.page ?: 0
        val last = if (book.sourceType == SourceType.PASTE) 0 else BookUnits.lastPart(book.pageCount)
        val start = BookUnits.partOf(startPage).coerceIn(0, last)
        val order = (start..last) + (start - 1 downTo 0)
        val parts = sortedMapOf<Int, ReaderContent>()
        for (part in order) {
            val text = deps.bookText.text(book, part)
            // Building and joining a long book's parts is real work: off the main thread.
            _content.value = withContext(Dispatchers.Default) {
                parts[part] = ReaderContent.of(part, text)
                ReaderContent.join(parts)
            }
        }
    }

    override fun onView(view: ReaderView) {
        val mode = if (view == ReaderView.Text) ReadingMode.REFLOW else ReadingMode.PAGE
        viewModelScope.launch { deps.prefs.setReadingMode(docSha, mode) }
    }

    @UserCommand
    override fun onSentence(id: Int) {
        val place = _content.value.places[id] ?: return
        viewModelScope.launch {
            val at = SavedPlace(place.page, place.charStart, PIPELINE_VERSION)
            if (player.loadAndPlay(docSha, at) == LoadResult.NO_VOICE) deps.voices.noVoice() // E-TTS-03 on Play
        }
    }

    override fun onCopy(text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        // The label is the app's name, never the book's (A6).
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
    }

    override fun onTextSize(sp: Int) {
        viewModelScope.launch { deps.settings.update { it.copy(reflowFontSp = sp) } }
    }
}
