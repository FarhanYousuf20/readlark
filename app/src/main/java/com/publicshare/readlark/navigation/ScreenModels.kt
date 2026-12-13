// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import android.app.Activity
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadUiState
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadViewModel
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoicesUiState
import com.publicshare.readlark.ui.screens.voices.VoicesViewModel
import com.publicshare.readlark.ui.screens.onboarding.WelcomeViewModel
import com.publicshare.readlark.ui.screens.settings.AboutViewModel
import com.publicshare.readlark.ui.screens.settings.LicenceEntry
import com.publicshare.readlark.ui.screens.settings.DiagnosticsViewModel
import com.publicshare.readlark.ui.screens.settings.DiagnosticsUiState
import com.publicshare.readlark.ui.screens.settings.StorageViewModel
import com.publicshare.readlark.ui.screens.settings.StorageUiState
import com.publicshare.readlark.ui.screens.settings.SettingsViewModel
import com.publicshare.readlark.ui.screens.settings.ThemeSetting
import com.publicshare.readlark.ui.screens.settings.SettingsUiState
import com.publicshare.readlark.ui.screens.player.SleepTimerViewModel
import com.publicshare.readlark.ui.screens.player.TimerPreset
import com.publicshare.readlark.ui.screens.player.SleepTimerState
import android.graphics.Bitmap
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.ui.screens.reader.ReaderPageViewModel
import com.publicshare.readlark.ui.screens.reader.ReaderContent
import com.publicshare.readlark.ui.screens.reader.ReaderTextState
import com.publicshare.readlark.ui.screens.reader.ReaderTextViewModel
import com.publicshare.readlark.ui.screens.reader.ReaderView
import com.publicshare.readlark.playback.Move
import com.publicshare.readlark.ui.screens.player.SpeedSheetState
import com.publicshare.readlark.ui.screens.reader.ReaderUiState
import com.publicshare.readlark.ui.screens.reader.ReaderViewModel
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.publicshare.readlark.importing.PasteOutcome
import com.publicshare.readlark.ui.screens.library.BookActionsUiState
import com.publicshare.readlark.ui.screens.library.BookDetailsUiState
import com.publicshare.readlark.ui.screens.library.LibraryUiState
import com.publicshare.readlark.ui.screens.library.LibraryViewModel
import com.publicshare.readlark.ui.screens.paste.PasteUiState
import com.publicshare.readlark.ui.screens.paste.PasteViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What the Library asks its screen to do (F02). */
sealed interface LibraryEffect {
    data class OpenReader(val docSha: String) : LibraryEffect

    /** E-IMP-05: the book's copy is gone; offer Choose file. */
    data class FileMissing(val docSha: String) : LibraryEffect
}

/** LB4 and LB5 for one book: the sheet's heading, its Details rows, and the cache the dialog names. */
data class BookSheet(val actions: BookActionsUiState, val details: BookDetailsUiState, val cacheMb: Int)

/** What the Library destination needs from its ViewModel. */
interface LibraryModel {
    val state: StateFlow<LibraryUiState>
    val effects: Flow<LibraryEffect>

    fun onPicked(uri: Uri)

    /** Opens the book, or reports its file missing (F02 "Detected on open"). */
    fun onOpen(docSha: String)

    fun onTrySample()

    /** SH5 (F10): open the donation page; the card never comes back. */
    fun onSupport() = Unit

    /** SH5: hide the card for good. */
    fun onNoThanks() = Unit

    suspend fun sheet(docSha: String): BookSheet?

    /** F02 Remove: stops it if playing, then removes it; a second call for the same book is ignored. */
    fun onRemove(docSha: String)

    /** F02 Rename: [title] trimmed, 1 to 120 characters, else ignored. */
    fun onRename(docSha: String, title: String)
}

/** What the Paste destination needs from its ViewModel. */
interface PasteModel {
    val state: StateFlow<PasteUiState>
    val done: Flow<PasteOutcome>

    fun onTitle(title: String)

    fun onText(text: String)

    fun onSave()

    /** True if the screen may close now; false while it asks "Discard this text?". */
    fun onBack(): Boolean

    fun onKeepEditing()
}

/**
 * Where the built destinations get their models: Hilt ViewModels in the app, fakes in the debug
 * menu's route demos and in navigation tests, which run without Hilt.
 */
@Suppress("LongParameterList") // one factory per real screen's model; it grows as screens become real
class ScreenModels(
    val library: @Composable () -> LibraryModel,
    val paste: @Composable () -> PasteModel,
    val reader: @Composable () -> ReaderModel,
    val readerText: @Composable () -> ReaderTextModel,
    val readerPages: @Composable () -> ReaderPageModel,
    val sleepTimer: @Composable () -> SleepTimerModel,
    val settings: @Composable () -> SettingsModel,
    val storage: @Composable () -> StorageModel,
    val diagnostics: @Composable () -> DiagnosticsModel,
    val about: @Composable () -> AboutModel,
    val welcome: @Composable () -> WelcomeModel,
    val voices: @Composable () -> VoicesModel,
    val voiceDownload: @Composable () -> VoiceDownloadModel,
)

/** VO1 Voices (F05). */
interface VoicesModel {
    val state: StateFlow<VoicesUiState>

    /** Read again (on return from VO2 or Storage). */
    fun refresh()

    /** The default voice, from the next sentence if a book is loaded (I5: never starts playback). */
    fun onSelect(kind: VoiceKind)

    fun onTryAgain(kind: VoiceKind)

    /** Re-runs the benchmark for the voice marked; returns it (VO3 shows a natural one). */
    fun onTestAgain(): VoiceKind
}

/** VO2 and VO3 for one voice (F05). */
interface VoiceDownloadModel {
    val state: StateFlow<VoiceDownloadUiState>

    /** Play asks the listener to agree in its own dialog (a large download, mobile data). */
    val confirm: Flow<Unit>

    fun onConfirm(activity: Activity)

    /** Back on screen: E-DL-01 is checked again. */
    fun onReturn()

    fun onCancel()

    fun onMobileData(allowed: Boolean)

    fun onRetry()

    fun onMakeDefault()

    fun onKeepCurrent()
}

/** ON1 Welcome (F11): leaving it ends first run; Add a PDF and Try the sample import as the Library does. */
interface WelcomeModel {
    /** The listener left ON1 (either button): first run is over. */
    fun onLeave()

    fun onPicked(uri: Uri)

    fun onTrySample()
}

/** ST4 About and ST5 Licences (F10): the version, the links, and every licence. */
interface AboutModel {
    val version: String
    val licences: StateFlow<List<LicenceEntry>>

    fun onSource()

    fun onPrivacy()

    fun onSupport()
}

/** ST3 Diagnostics (F10): the private log, Share and Clear. */
interface DiagnosticsModel {
    val state: StateFlow<DiagnosticsUiState>

    /** Writes the log to a file and opens the system share sheet; nothing is sent by the app. */
    fun onShare()

    fun onClear()
}

/** ST2 Storage (F09): what the app stores, and Clear for the listening cache. */
interface StorageModel {
    val state: StateFlow<StorageUiState>

    /** Deletes every unpinned segment; the confirmation is a snackbar (F09). */
    fun onClearCache()

    /** F05 Remove: the natural voice's files, rates and audio; a book reading with it goes on in the next voice. */
    fun onRemoveVoice() = Unit
}

/** ST1 Settings on DataStore (F09): every change applies at once. */
interface SettingsModel {
    val state: StateFlow<SettingsUiState>

    /** PL3 for the app default speed: no "Use for all books" (it already is). */
    val speed: StateFlow<SpeedSheetState>

    fun onTheme(theme: ThemeSetting)

    fun onHideTitle(on: Boolean)

    fun onNoBackup(on: Boolean)

    fun onMobileData(on: Boolean)

    fun onDefaultSpeed(speed: Float)
}

/** PL4, the sleep timer of the loaded book (F08). */
interface SleepTimerModel {
    val state: StateFlow<SleepTimerState>

    /** Starts the preset and remembers it for the sheet. Never plays (I5). */
    fun onPreset(preset: TimerPreset)

    /** +5 or +15 min. */
    fun onExtend(minutes: Int)

    fun onTurnOff()
}

/** The Reader's page view (F07 RD1, P4-10b): the PDF's own pages and where the sentence is on them. */
interface ReaderPageModel {
    /** Pages in the book; 0 for a paste, which has none (its Reader shows the Text view). */
    val pageCount: StateFlow<Int>

    /** The book's scanned pages (0-based): the page view's scan banner (F07, RD1-scan). */
    val scanned: StateFlow<Set<Int>>

    /** Pages extracted so far: a page's line boxes may arrive after its image (just imported). */
    val extracted: StateFlow<Int>

    /** The page of the sentence being read, else of the saved one: the page view follows it. */
    val page: StateFlow<Int>

    /** Page [index] drawn [widthPx] wide; null when it could not be drawn (the page error, I11). */
    suspend fun image(index: Int, widthPx: Int): Bitmap?

    /** Page [index]'s line boxes, for the highlight and taps; null if it has none. */
    suspend fun geometry(index: Int): PageText?
}

/** The Reader's book text (F07, P4-10a): the view, the text view's content and highlight, tap to read. */
interface ReaderTextModel {
    /** Page or Text, remembered per book (A3 `Document.readingMode`). */
    val view: StateFlow<ReaderView>

    /** The text view: exactly the spoken units, the current sentence, the app's text size. Null until loaded. */
    val text: StateFlow<ReaderTextState?>

    /** Where each sentence is in the text view, for following the sentence. */
    val content: StateFlow<ReaderContent>

    fun onView(view: ReaderView)

    /** Tap (or "Read from here") on sentence [id]: plays from it. A user command (I5). */
    fun onSentence(id: Int)

    /** Long-press Copy: the only way text leaves the Reader (F07). */
    fun onCopy(text: String)

    fun onTextSize(sp: Int)
}

/** RD1 on the player (P4-08d): the book, where it is, and the player card. Null until the row loads. */
interface ReaderModel {
    val state: StateFlow<ReaderUiState?>

    /** Play, Pause, or Replay (asks first, F03 Ended). A user command (I5). */
    fun onPlayPause()

    fun onMove(move: Move)

    fun onBack30()

    fun onForward30()

    /** The scrubber, as a share of the chapter. */
    fun onSeek(fraction: Float)

    /** PL3 for this book (F04): speed, tiers from the voice's measured rate, wait. Null until loaded. */
    val speed: StateFlow<SpeedSheetState?>

    /** F11 ON2 "Not now": the offer is hidden for good. */
    fun onNotNow() = Unit

    /** F11 ON2 Download: the natural voice downloads in the card; listening goes on. */
    fun onDownloadNatural() = Unit

    /** F11 step 7: Cancel in the card. */
    fun onCancelDownload() = Unit

    /** A new speed: remembered for this book, heard within 0.5 s if it is the one loaded (F04). */
    fun onSpeed(speed: Float)

    /** "Use for all books": this speed becomes the app default (F04). */
    fun onUseSpeedForAll()
}

val LocalScreenModels = staticCompositionLocalOf {
    ScreenModels(
        library = { hiltViewModel<LibraryViewModel>() },
        paste = { hiltViewModel<PasteViewModel>() },
        reader = { hiltViewModel<ReaderViewModel>() },
        readerText = { hiltViewModel<ReaderTextViewModel>() },
        readerPages = { hiltViewModel<ReaderPageViewModel>() },
        sleepTimer = { hiltViewModel<SleepTimerViewModel>() },
        settings = { hiltViewModel<SettingsViewModel>() },
        storage = { hiltViewModel<StorageViewModel>() },
        diagnostics = { hiltViewModel<DiagnosticsViewModel>() },
        about = { hiltViewModel<AboutViewModel>() },
        welcome = { hiltViewModel<WelcomeViewModel>() },
        voices = { hiltViewModel<VoicesViewModel>() },
        voiceDownload = { hiltViewModel<VoiceDownloadViewModel>() },
    )
}
