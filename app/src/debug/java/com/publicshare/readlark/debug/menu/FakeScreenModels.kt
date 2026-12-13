// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import android.app.Activity
import com.publicshare.readlark.navigation.VoiceDownloadModel
import com.publicshare.readlark.navigation.VoicesModel
import com.publicshare.readlark.ui.screens.voices.VoiceAvailability
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadUiState
import com.publicshare.readlark.ui.screens.voices.VoiceOption
import com.publicshare.readlark.ui.screens.voices.VoicesUiState
import com.publicshare.readlark.navigation.WelcomeModel
import com.publicshare.readlark.ui.screens.settings.LicenceEntry
import com.publicshare.readlark.navigation.AboutModel
import com.publicshare.readlark.ui.screens.settings.DiagnosticsUiState
import com.publicshare.readlark.navigation.DiagnosticsModel
import com.publicshare.readlark.ui.screens.settings.StorageUiState
import com.publicshare.readlark.navigation.StorageModel
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.settings.ThemeSetting
import com.publicshare.readlark.ui.screens.settings.SettingsUiState
import com.publicshare.readlark.navigation.SettingsModel
import com.publicshare.readlark.ui.screens.player.TimerPreset
import com.publicshare.readlark.ui.screens.player.SleepTimerState
import com.publicshare.readlark.navigation.SleepTimerModel
import com.publicshare.readlark.navigation.ReaderModel
import com.publicshare.readlark.navigation.ReaderPageModel
import com.publicshare.readlark.navigation.ReaderTextModel
import com.publicshare.readlark.ui.screens.reader.ReaderBlock
import com.publicshare.readlark.ui.screens.reader.ReaderContent
import com.publicshare.readlark.ui.screens.reader.ReaderSentence
import com.publicshare.readlark.ui.screens.reader.ReaderTextState
import com.publicshare.readlark.ui.screens.reader.ReaderView
import com.publicshare.readlark.ui.screens.reader.SentencePlace
import com.publicshare.readlark.playback.Move
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.screens.player.SpeedSheetState
import com.publicshare.readlark.ui.screens.reader.ReaderPlayer
import com.publicshare.readlark.ui.screens.reader.ReaderUiState
import android.net.Uri
import com.publicshare.readlark.importing.PasteOutcome
import com.publicshare.readlark.navigation.AppRoutes
import com.publicshare.readlark.navigation.BookSheet
import com.publicshare.readlark.navigation.LibraryEffect
import com.publicshare.readlark.navigation.LibraryModel
import com.publicshare.readlark.ui.screens.library.BookActionsUiState
import com.publicshare.readlark.ui.screens.library.BookDetailsUiState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import com.publicshare.readlark.navigation.PasteModel
import com.publicshare.readlark.navigation.ScreenModels
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.screens.library.LibraryBook
import com.publicshare.readlark.ui.screens.library.LibraryUiState
import com.publicshare.readlark.ui.screens.paste.PasteUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update

/** [count] fake books, "Book 01"…, for route demos and navigation tests that run without Hilt. */
fun fakeShelf(count: Int): LibraryUiState = LibraryUiState(
    books = List(count) { i ->
        val n = (i + 1).toString().padStart(2, '0')
        // The first book is the routes' sample, so the debug menu's book sheets have a book to show.
        val docSha = if (i == 0) AppRoutes.SAMPLE_DOC_SHA else "fake-$n"
        LibraryBook(docSha, "Book $n", "12 pages · today", BookCover.Letter('B', i), BookRowStatus.New)
    },
    voiceName = "Phone voice",
)

class FakeLibraryModel(state: LibraryUiState) : LibraryModel {
    private val _state = MutableStateFlow(state)
    override val state: StateFlow<LibraryUiState> = _state
    private val _effects = Channel<LibraryEffect>(Channel.BUFFERED)
    override val effects: Flow<LibraryEffect> = _effects.receiveAsFlow()
    val removed = mutableListOf<String>()

    override fun onPicked(uri: Uri) = Unit

    override fun onOpen(docSha: String) {
        _effects.trySend(LibraryEffect.OpenReader(docSha))
    }

    override fun onTrySample() = Unit

    override suspend fun sheet(docSha: String): BookSheet? {
        val book = _state.value.books.firstOrNull { it.docSha == docSha } ?: return null
        val details = BookDetailsUiState(book.title, listOf("Pages" to "12", "Listening cache" to "4 MB"))
        return BookSheet(BookActionsUiState(docSha, book.title, book.meta, book.cover), details, FAKE_CACHE_MB)
    }

    override fun onRename(docSha: String, title: String) {
        _state.update { s ->
            s.copy(books = s.books.map { if (it.docSha == docSha) it.copy(title = title.trim()) else it })
        }
    }

    override fun onRemove(docSha: String) {
        removed += docSha
        _state.update { s -> s.copy(books = s.books.filterNot { it.docSha == docSha }) }
    }
}

private const val FAKE_CACHE_MB = 4
private const val FAKE_READER_TITLE = "Book 01"

class FakePasteModel : PasteModel {
    private val _state = MutableStateFlow(PasteUiState())
    override val state: StateFlow<PasteUiState> = _state
    override val done = emptyFlow<PasteOutcome>()

    override fun onTitle(title: String) = _state.update { it.copy(title = title) }

    override fun onText(text: String) = _state.update { it.copy(text = text) }

    override fun onSave() = Unit

    override fun onBack(): Boolean = _state.value.text.isBlank().also { blank ->
        if (!blank) _state.update { it.copy(confirmDiscard = true) }
    }

    override fun onKeepEditing() = _state.update { it.copy(confirmDiscard = false) }
}

/** The Reader on a fake book: Play toggles, nothing else moves (navigation and route demos). */
class FakeReaderModel(title: String) : ReaderModel {
    private val player = ReaderPlayer(
        position = 0f,
        positionDescription = "Chapter 1, 0 of 4 minutes",
        elapsed = "0:00",
        chapter = "Chapter 1 of 1",
        remaining = "\u22124:00",
        playState = PlayButtonState.Play,
        speed = "1.0x",
        speedDescription = "Speed 1.0 times. Change speed",
        voice = "Phone voice",
        timer = null,
        timerDescription = null,
    )
    private val _state = MutableStateFlow<ReaderUiState?>(ReaderUiState(title, "Chapter 1 · Page 1", player = player))
    override val state: StateFlow<ReaderUiState?> = _state

    override fun onPlayPause() = _state.update { s ->
        val playing = s?.player?.playState == PlayButtonState.Pause
        s?.copy(player = s.player.copy(playState = if (playing) PlayButtonState.Play else PlayButtonState.Pause))
    }

    override fun onMove(move: Move) = Unit

    override fun onBack30() = Unit

    override fun onForward30() = Unit

    override fun onSeek(fraction: Float) = Unit

    private val _speed =
        MutableStateFlow<SpeedSheetState?>(SpeedSheetState(speed = 1f, liveLimit = 1f, voice = "Phone voice"))
    override val speed: StateFlow<SpeedSheetState?> = _speed

    override fun onSpeed(speed: Float) = _speed.update { it?.copy(speed = speed) }

    override fun onUseSpeedForAll() = Unit
}

/** The Reader's text on a fake book: two short paragraphs; the view switches, nothing plays. */
class FakeReaderTextModel : ReaderTextModel {
    private val sentences = listOf(
        "By the time the river froze, the town had stopped asking where the sound came from.",
        "It was simply there, under the wind and the dogs and the church bell.",
        "Ada climbed the ridge on the third morning of the cold.",
    ).mapIndexed { i, text -> ReaderSentence(i, text) }
    private val fake = ReaderContent(
        listOf(ReaderBlock.Paragraph(sentences.take(2)), ReaderBlock.Paragraph(sentences.drop(2))),
        sentences.associate { it.id to SentencePlace(0, it.id * FAKE_CHARS) },
    )
    private val _view = MutableStateFlow(ReaderView.Page)
    override val view: StateFlow<ReaderView> = _view
    private val _text = MutableStateFlow<ReaderTextState?>(ReaderTextState(fake.blocks, current = 0))
    override val text: StateFlow<ReaderTextState?> = _text
    override val content: StateFlow<ReaderContent> = MutableStateFlow(fake)

    override fun onView(view: ReaderView) = _view.update { view }

    override fun onSentence(id: Int) = _text.update { it?.copy(current = id) }

    override fun onCopy(text: String) = Unit

    override fun onTextSize(sp: Int) = _text.update { it?.copy(textSize = sp) }
}

private const val FAKE_CHARS = 100

/** ON1 that only remembers being left (route demos and navigation tests). */
class FakeWelcomeModel : WelcomeModel {
    override fun onLeave() = Unit

    override fun onPicked(uri: android.net.Uri) = Unit

    override fun onTrySample() = Unit
}

/** About with a made-up version and two licences; links do nothing (route demos and navigation tests). */
class FakeAboutModel : AboutModel {
    override val version = "0.1.0"
    override val licences: StateFlow<List<LicenceEntry>> = MutableStateFlow(
        listOf(
            LicenceEntry("a", "AndroidX Media3", "Apache License 2.0", "Apache License, Version 2.0"),
            LicenceEntry("b", "Manrope", "SIL Open Font License 1.1", "SIL Open Font License, Version 1.1"),
        ),
    )

    override fun onSource() = Unit

    override fun onPrivacy() = Unit

    override fun onSupport() = Unit
}

/** An empty diagnostics log (route demos and navigation tests). */
class FakeDiagnosticsModel : DiagnosticsModel {
    override val state: StateFlow<DiagnosticsUiState> = MutableStateFlow(DiagnosticsUiState(emptyList(), 0.0, 0))

    override fun onShare() = Unit

    override fun onClear() = Unit
}

/** Storage with made-up sizes; Clear empties the cache (route demos and navigation tests). */
class FakeStorageModel : StorageModel {
    private val _state =
        MutableStateFlow(StorageUiState(voiceMb = null, cacheMb = 12.4, booksMb = 3.2, books = 2, freeGb = 8.0))
    override val state: StateFlow<StorageUiState> = _state

    override fun onClearCache() = _state.update { it.copy(cacheMb = 0.0) }
}

/** Settings kept in memory (route demos and navigation tests). */
class FakeSettingsModel : SettingsModel {
    private val _state = MutableStateFlow(SettingsUiState(VoiceKind.Phone, VoiceTier.LiveUpTo(1f)))
    override val state: StateFlow<SettingsUiState> = _state
    private val _speed = MutableStateFlow(SpeedSheetState(speed = 1f, liveLimit = 1f, voice = "Phone voice"))
    override val speed: StateFlow<SpeedSheetState> = _speed

    override fun onTheme(theme: ThemeSetting) = _state.update { it.copy(theme = theme) }

    override fun onHideTitle(on: Boolean) = _state.update { it.copy(hideTitle = on) }

    override fun onNoBackup(on: Boolean) = _state.update { it.copy(noBackup = on) }

    override fun onMobileData(on: Boolean) = _state.update { it.copy(mobileData = on) }

    override fun onDefaultSpeed(speed: Float) {
        _state.update { it.copy(defaultSpeed = speed) }
        _speed.update { it.copy(speed = speed) }
    }
}

/** A sleep timer that only remembers what was chosen (route demos and navigation tests). */
class FakeSleepTimerModel : SleepTimerModel {
    private val _state = MutableStateFlow<SleepTimerState>(SleepTimerState.Off())
    override val state: StateFlow<SleepTimerState> = _state

    override fun onPreset(preset: TimerPreset) {
        _state.value = when (preset) {
            is TimerPreset.Minutes -> SleepTimerState.Running(preset.minutes * SECONDS_PER_MINUTE, preset.minutes)
            TimerPreset.EndOfChapter -> SleepTimerState.UntilChapterEnd(1)
        }
    }

    override fun onExtend(minutes: Int) = Unit

    override fun onTurnOff() {
        _state.value = SleepTimerState.Off()
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60
    }
}

/** No PDF behind the fake Reader: the page view draws nothing (route demos and navigation tests). */
class FakeReaderPageModel : ReaderPageModel {
    override val pageCount: StateFlow<Int> = MutableStateFlow(0)
    override val page: StateFlow<Int> = MutableStateFlow(0)
    override val extracted: StateFlow<Int> = MutableStateFlow(0)
    override val scanned: StateFlow<Set<Int>> = MutableStateFlow(emptySet())

    override suspend fun image(index: Int, widthPx: Int): android.graphics.Bitmap? = null

    override suspend fun geometry(index: Int): com.publicshare.readlark.text.PageText? = null
}

/** VO1 with the phone voice and both natural voices to download. */
class FakeVoicesModel : VoicesModel {
    override val state: StateFlow<VoicesUiState> = MutableStateFlow(
        VoicesUiState(
            listOf(
                VoiceOption(VoiceKind.Natural, VoiceAvailability.NotInstalled, sizeMb = 295),
                VoiceOption(VoiceKind.NaturalLighter, VoiceAvailability.NotInstalled, sizeMb = 87),
                VoiceOption(VoiceKind.Phone, VoiceAvailability.Installed),
            ),
            VoiceKind.Phone,
        ),
    )

    override fun refresh() = Unit

    override fun onSelect(kind: VoiceKind) = Unit

    override fun onTryAgain(kind: VoiceKind) = Unit

    override fun onTestAgain(): VoiceKind = state.value.selected
}

/** VO2 part-way through the download. */
class FakeVoiceDownloadModel : VoiceDownloadModel {
    override val state: StateFlow<VoiceDownloadUiState> = MutableStateFlow(downloading)
    override val confirm: Flow<Unit> = emptyFlow()

    override fun onConfirm(activity: Activity) = Unit

    override fun onReturn() = Unit

    override fun onCancel() = Unit

    override fun onMobileData(allowed: Boolean) = Unit

    override fun onRetry() = Unit

    override fun onMakeDefault() = Unit

    override fun onKeepCurrent() = Unit
}

/** Fake models: a shelf of [books], an empty Paste screen, and the Reader on the first book. */
fun fakeScreenModels(books: Int = FAKE_SHELF): ScreenModels {
    val library = FakeLibraryModel(fakeShelf(books))
    val paste = FakePasteModel()
    val reader = FakeReaderModel(FAKE_READER_TITLE)
    val readerText = FakeReaderTextModel()
    val readerPages = FakeReaderPageModel()
    val sleepTimer = FakeSleepTimerModel()
    val settings = FakeSettingsModel()
    val storage = FakeStorageModel()
    val diagnostics = FakeDiagnosticsModel()
    val about = FakeAboutModel()
    val welcome = FakeWelcomeModel()
    val voices = FakeVoicesModel()
    val voiceDownload = FakeVoiceDownloadModel()
    return ScreenModels(
        library = { library },
        paste = { paste },
        reader = { reader },
        readerText = { readerText },
        readerPages = { readerPages },
        sleepTimer = { sleepTimer },
        settings = { settings },
        storage = { storage },
        diagnostics = { diagnostics },
        about = { about },
        welcome = { welcome },
        voices = { voices },
        voiceDownload = { voiceDownload },
    )
}

const val FAKE_SHELF = 30
