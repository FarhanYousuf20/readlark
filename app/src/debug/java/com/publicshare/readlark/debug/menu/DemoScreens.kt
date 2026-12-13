// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.runtime.Composable
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.MiniPlayerHost
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.screens.player.SleepTimerState
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.screens.library.LibraryUiState
import com.publicshare.readlark.ui.screens.onboarding.WelcomeActions
import com.publicshare.readlark.ui.screens.onboarding.WelcomeScreen
import com.publicshare.readlark.ui.screens.settings.AboutActions
import com.publicshare.readlark.ui.screens.settings.AboutScreen
import com.publicshare.readlark.ui.screens.settings.DiagnosticsActions
import com.publicshare.readlark.ui.screens.settings.DiagnosticsScreen
import com.publicshare.readlark.ui.screens.settings.LicenceScreen
import com.publicshare.readlark.ui.screens.settings.LicencesScreen
import com.publicshare.readlark.ui.screens.settings.SettingsActions
import com.publicshare.readlark.ui.screens.settings.SettingsScreen
import com.publicshare.readlark.ui.screens.settings.StorageActions
import com.publicshare.readlark.ui.screens.settings.StorageScreen
import com.publicshare.readlark.ui.screens.shared.DiagnosticsEmpty
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadActions
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadScreen
import com.publicshare.readlark.ui.screens.voices.VoicesActions
import com.publicshare.readlark.ui.screens.voices.VoicesScreen
import com.publicshare.readlark.ui.screens.shared.EmptyScreen
import com.publicshare.readlark.ui.screens.shared.LibraryLoading
import com.publicshare.readlark.ui.screens.shared.LoadingScreen

/**
 * One screen of the design, by its code (`design/README.md`). [content] is null until the screen is
 * built (Phase 3); the menu then shows a placeholder with [note]. `DemoScreensTest` keeps this list
 * in step with the README.
 */
data class DemoScreen(
    val code: String,
    val title: String,
    val group: String,
    val note: String,
    val content: (@Composable () -> Unit)? = null,
)

/** Every screen code in `design/README.md`, in its order, grouped as there. */
object DemoScreens {
    val all: List<DemoScreen> = listOf(
        DemoScreen("ON-U3-01", "Onboarding step 1: Welcome", "Onboarding (U3 flow)", "") {
            WelcomeScreen(WelcomeActions())
        },
        DemoScreen(
            "ON-U3-02",
            "Onboarding step 2: Android's file picker",
            "Onboarding (U3 flow)",
            "Android's own file picker: not built (P3-27)",
        ),
        DemoScreen("ON-U3-03", "Onboarding step 3: First import", "Onboarding (U3 flow)", "") {
            FirstImportDemo(scan = false)
        },
        DemoScreen("ON-U3-04", "Onboarding step 4: Ready to play", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step4)
        },
        DemoScreen("ON-U3-05", "Onboarding step 5: Listening, phone voice", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step5)
        },
        DemoScreen("ON-U3-06", "Onboarding step 6: Natural voice offer", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step6)
        },
        DemoScreen("ON-U3-07", "Onboarding step 7: Downloading", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step7)
        },
        DemoScreen("ON-U3-08", "Onboarding step 8: Natural voice ready", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step8)
        },
        DemoScreen("ON-U3-09", "Onboarding step 9: Listening, natural voice", "Onboarding (U3 flow)", "") {
            FirstRunReaderDemo(step9)
        },
        DemoScreen("LB1-empty", "LB1 Library, empty", "Library", "") {
            LibraryScreen(LibraryUiState(), LibraryActions())
        },
        DemoScreen("LB1-books", "LB1 Library, four books, mini player", "Library", "") {
            MiniPlayerHost(fakeNowPlaying(PlayButtonState.Pause), {}, {}) {
                LibraryScreen(fakeLibrary, LibraryActions())
            }
        },
        DemoScreen("LB1-font200", "LB1 Library at 200% font size", "Library", "") {
            NonLinearFontScale(2f) {
                MiniPlayerHost(fakeNowPlaying(PlayButtonState.Play), {}, {}) {
                    LibraryScreen(fakeLibrary.copy(books = fakeBooks.take(2)), LibraryActions())
                }
            }
        },
        DemoScreen("LB2-importing", "LB2 Import in progress and failed", "Library", "") {
            ImportingDemo(failedSnackbar = true)
        },
        DemoScreen("LB3-paste", "LB3 Paste text", "Library", "") { PasteDemo(fakePaste) },
        DemoScreen("LB3-over", "LB3 Paste text, over the limit", "Library", "") { PasteDemo(fakePasteOver) },
        DemoScreen("LB4-actions", "LB4 Book actions sheet", "Library", "") { BookActionsDemo() },
        DemoScreen("LB5-remove", "LB5 Remove book confirm", "Library", "") { RemoveDemo(removing = false) },
        DemoScreen("RD1-playing", "RD1 Reader, page view, playing", "Reader", "") { ReaderDemo(PlayButtonState.Pause) },
        DemoScreen("RD1-preparing", "RD1 Reader, preparing audio", "Reader", "") {
            ReaderDemo(PlayButtonState.Preparing, preparingStatus(PREPARING_SECONDS))
        },
        DemoScreen("RD1-scan", "RD1 Reader, scanned page", "Reader", "") { ReaderScanDemo() },
        DemoScreen("RD1-error", "RD1 Reader, page could not be shown", "Reader", "") { ReaderErrorDemo(failures = 1) },
        DemoScreen("RD2-reflow", "RD2 Reader, text view, playing", "Reader", "") {
            TextViewDemo(PlayButtonState.Pause)
        },
        DemoScreen("RD2-textsize", "RD2 Reader, text size sheet", "Reader", "") { TextSizeDemo(TEXT_SIZE_SHEET) },
        DemoScreen("PL1-states", "PL1 Mini player states", "Player", "") { MiniPlayerStatesDemo() },
        DemoScreen("PL2-finished", "PL2 Player, end of book", "Player", "") { FinishedDemo(restart = false) },
        DemoScreen("PL3-live", "PL3 Speed sheet, within live limit", "Player", "") { SpeedDemo(speedLive) },
        DemoScreen("PL3-ahead", "PL3 Speed sheet, above live limit", "Player", "") { SpeedDemo(speedAhead) },
        DemoScreen("PL3-phonevoice", "PL3 Speed sheet, phone voice", "Player", "") { SpeedDemo(speedPhone) },
        DemoScreen("PL4-off", "PL4 Sleep timer sheet", "Player", "") { SleepTimerDemo(SleepTimerState.Off()) },
        DemoScreen("PL4-running", "PL4 Sleep timer running", "Player", "") { SleepTimerDemo(timerRunning) },
        DemoScreen("PL5-chapters", "PL5 Chapters sheet (v1.1)", "Player", "v1.1: not in v1 (P3-17)"),
        DemoScreen("PL6-long", "PL6 Long wait with offer", "Player", "") { LongWaitDemo() },
        DemoScreen("VO1-installed", "VO1 Voices, natural installed", "Voices", "") {
            VoicesScreen(voicesInstalled, VoicesActions())
        },
        DemoScreen("VO1-unsupported", "VO1 Voices, unsupported phone", "Voices", "") {
            VoicesScreen(voicesUnsupported, VoicesActions())
        },
        DemoScreen("VO2-downloading", "VO2 Voice download in progress", "Voices", "") {
            VoiceDownloadScreen(downloading, VoiceDownloadActions())
        },
        DemoScreen("VO2-wifi", "VO2 Voice download, waiting for Wi-Fi", "Voices", "") {
            VoiceDownloadScreen(waitingForWifi, VoiceDownloadActions())
        },
        DemoScreen("VO2-space", "VO2 Voice download, not enough space", "Voices", "") {
            VoiceDownloadScreen(noSpace, VoiceDownloadActions())
        },
        DemoScreen("VO2-failed", "VO2 Voice download failed", "Voices", "") {
            VoiceDownloadScreen(downloadFailed, VoiceDownloadActions())
        },
        DemoScreen("VO3-running", "VO3 Benchmark running", "Voices", "") {
            VoiceDownloadScreen(testRunning, VoiceDownloadActions())
        },
        DemoScreen("VO3-result", "VO3 Benchmark result", "Voices", "") {
            VoiceDownloadScreen(testLive, VoiceDownloadActions())
        },
        DemoScreen("ST1-settings", "ST1 Settings", "Settings", "") { SettingsScreen(settings, SettingsActions()) },
        DemoScreen("ST2-storage", "ST2 Storage", "Settings", "") { StorageScreen(storage, StorageActions()) },
        DemoScreen("ST3-diagnostics", "ST3 Diagnostics", "Settings", "") {
            DiagnosticsScreen(diagnostics, DiagnosticsActions())
        },
        DemoScreen("ST4-about", "ST4 About", "Settings", "") { AboutScreen(ABOUT_VERSION, AboutActions()) },
        DemoScreen("ST5-licences", "ST5 Licences", "Settings", "") { LicencesScreen(fakeLicences(), {}, {}) },
        DemoScreen(
            "SY1-notification",
            "SY1 Media notification",
            "System surfaces",
            "Drawn by Android from the media session (P4-08)",
        ),
        DemoScreen(
            "SY2-lockscreen",
            "SY2 Lock screen",
            "System surfaces",
            "Drawn by Android from the media session (P4-08)",
        ),
        DemoScreen(
            "SY3-metadata",
            "SY3 Bluetooth, car and watch metadata",
            "System surfaces",
            "Drawn by the car or watch from the media session (P4-08)",
        ),
        DemoScreen(
            "SY4-share",
            "SY4 Share target",
            "System surfaces",
            "Android's share sheet; the import runs in the app (P2-02)",
        ),
        DemoScreen("SH1-loading", "SH1 Loading", "Shared states", "") { LoadingScreen(LibraryLoading) },
        DemoScreen("SH2-empty", "SH2 Empty states", "Shared states", "") { EmptyScreen(DiagnosticsEmpty, onBack = {}) },
        DemoScreen("SH3-snackbars", "SH3 Snackbars", "Shared states", "") { SnackbarsDemo() },
        DemoScreen("SH3-dialogs", "SH3 Error dialogs", "Shared states", "") { DialogScreenDemo(lockedDialog) },
        DemoScreen("SH3-banners", "SH3 Banners and Cooling down", "Shared states", "") { CoolingDownDemo() },
        DemoScreen("SH4-confirm", "SH4 Confirmation with undo", "Shared states", "") {
            ConfirmationDemo(R.string.removed_book, 120)
        },
        DemoScreen("SH5-donation", "SH5 Donation card (once)", "Shared states", "") {
            MiniPlayerHost(fakeNowPlaying(PlayButtonState.Play), {}, {}) {
                LibraryScreen(fakeLibrary.copy(books = fakeBooks.take(3), donationCard = true), LibraryActions())
            }
        },
    )

    fun byCode(code: String): DemoScreen? = all.firstOrNull { it.code == code }
}

private const val PREPARING_SECONDS = 12 // RD1-preparing: "about 12 seconds"
