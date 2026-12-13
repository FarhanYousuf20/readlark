// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import android.annotation.SuppressLint
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import com.publicshare.readlark.navigation.LocalScreenModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.publicshare.readlark.ui.screens.paste.PasteUiState
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.navigation.MiniPlayerHost
import com.publicshare.readlark.ui.screens.shared.DelayedLoadingScreen
import com.publicshare.readlark.ui.screens.shared.LibraryLoading
import com.publicshare.readlark.ui.screens.shared.LoadingScreen
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.screens.player.SleepTimerState
import com.publicshare.readlark.ui.screens.settings.SettingsActions
import com.publicshare.readlark.ui.screens.settings.DiagnosticsActions
import com.publicshare.readlark.ui.screens.settings.DiagnosticsScreen
import com.publicshare.readlark.ui.screens.settings.LicenceScreen
import com.publicshare.readlark.ui.screens.settings.SettingsScreen
import com.publicshare.readlark.ui.screens.settings.StorageActions
import com.publicshare.readlark.ui.screens.settings.StorageScreen
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadActions
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadScreen
import com.publicshare.readlark.ui.screens.voices.VoicesActions
import com.publicshare.readlark.ui.screens.voices.VoicesScreen
import com.publicshare.readlark.ui.screens.player.TimerPreset
import com.publicshare.readlark.ui.components.TEXT_SIZE_MIN
import com.publicshare.readlark.ui.components.TEXT_SIZE_MAX
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.nowplaying.NowPlaying
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import com.publicshare.readlark.R
import com.publicshare.readlark.debug.IconGalleryScreen
import com.publicshare.readlark.debug.ResponsiveSampleScreen
import com.publicshare.readlark.debug.TokenSwatchScreen
import com.publicshare.readlark.dev.DevOverrideState
import com.publicshare.readlark.navigation.AppNavHost
import com.publicshare.readlark.navigation.AppRoutes
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.SwitchRow
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Spacing
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Developer screens from Phase 1, shown above the design's screens. */
private val devScreens: List<DemoScreen> = listOf(
    DemoScreen("dev-tokens", "Token swatches (P1-03)", "Dev", "") { TokenSwatchScreen() },
    DemoScreen("dev-icons", "Icon gallery (P1-05)", "Dev", "") { IconGalleryScreen() },
    DemoScreen("dev-responsive", "Responsive sample (P1-04)", "Dev", "") { ResponsiveSampleScreen() },
)

/** Every route of the app's nav graph (P2-01); a sheet opens over the screen that hosts it. */
internal val routeScreens: List<DemoScreen> =
    AppRoutes.screens.map { route ->
        val name = route::class.simpleName.orEmpty()
        DemoScreen("route-$name", "$name route", ROUTES_GROUP, "") { WithFakeModels { AppNavHost(route) } }
    } + AppRoutes.sheets.map { sheet ->
        val name = sheet::class.simpleName.orEmpty()
        DemoScreen("sheet-$name", "$name sheet", ROUTES_GROUP, "") {
            WithFakeModels { AppNavHost(sheet.host, startSheet = sheet) }
        }
    }

private const val ROUTES_GROUP = "Routes (P2-01)"

/** Route demos show fake books: they are about navigation, and run in tests without Hilt. */
@Composable
fun WithFakeModels(content: @Composable () -> Unit) {
    val models = remember { fakeScreenModels() }
    CompositionLocalProvider(LocalScreenModels provides models, content = content)
}

/** The Library with a fake loaded book (P2-04), one entry per mini player state; Play toggles it. */
internal val miniPlayerScreens: List<DemoScreen> =
    listOf(PlayButtonState.Play, PlayButtonState.Pause, PlayButtonState.Preparing).map { start ->
        val name = start.name.lowercase()
        DemoScreen("mini-player-$name", "Library, mini player $name", "Mini player (P2-04)", "") {
            var state by remember { mutableStateOf(start) }
            WithFakeModels {
                AppNavHost(
                    Route.Library,
                    nowPlaying = fakeNowPlaying(state),
                    onPlayPause = {
                        state = if (state == PlayButtonState.Pause) PlayButtonState.Play else PlayButtonState.Pause
                    },
                )
            }
        }
    }

/** Sample data in the words of the LB1 mockup; debug builds only. */
internal fun fakeNowPlaying(state: PlayButtonState) = NowPlaying(
    docSha = AppRoutes.SAMPLE_DOC_SHA,
    title = "The Quiet Engine",
    meta = "Page 128 · 2 h 10 min left",
    cover = BookCover.Letter('Q', 0),
    progress = 0.41f,
    playState = state,
)

/**
 * Screen states that have no design image of their own, so they are not in `DemoScreens` (which
 * follows design/README.md), each under its screen's code plus the state.
 */
internal val stateScreens: List<DemoScreen> = listOf(
    DemoScreen("SH1-loading-waiting", "SH1 Loading, first 150 ms (title only)", "Shared states", "") {
        LoadingScreen(LibraryLoading.copy(rowsVisible = false))
    },
    DemoScreen("SH1-loading-timed", "SH1 Loading, live timing (rows after 150 ms)", "Shared states", "") {
        DelayedLoadingScreen(LibraryLoading)
    },
    DemoScreen("SH3-dialogs-choose-file", "SH3 E-IMP-05: Choose file, Not now", "Shared states", "") {
        DialogScreenDemo(chooseFileDialog)
    },
    DemoScreen("SH3-dialogs-no-voice", "SH3 E-TTS-03: Open settings, Not now", "Shared states", "") {
        DialogScreenDemo(noVoiceDialog)
    },
    DemoScreen("SH4-confirm-cache", "SH4 Listening cache cleared", "Shared states", "") {
        ConfirmationDemo(R.string.cache_cleared, 840)
    },
    DemoScreen("SH4-confirm-voice", "SH4 Natural voice removed", "Shared states", "") {
        ConfirmationDemo(R.string.voice_removed, 351)
    },
    DemoScreen("SH5-donation-dismissed", "SH5 Donation card dismissed (gone for good)", "Shared states", "") {
        MiniPlayerHost(fakeNowPlaying(PlayButtonState.Play), {}, {}) {
            LibraryScreen(fakeLibrary.copy(books = fakeBooks.take(3)), LibraryActions())
        }
    },
    DemoScreen("LB2-importing-quiet", "LB2 Importing, no snackbar", "Library", "") {
        ImportingDemo(failedSnackbar = false)
    },
    DemoScreen("LB3-paste-empty", "LB3 Empty (Save disabled, hint)", "Library", "") { PasteDemo(PasteUiState()) },
    DemoScreen("LB3-paste-saving", "LB3 Saving", "Library", "") { PasteDemo(fakePaste.copy(saving = true)) },
    DemoScreen("LB3-paste-discard", "LB3 Discard this text?", "Library", "") {
        PasteDemo(fakePaste.copy(confirmDiscard = true))
    },
    DemoScreen("LB4-actions-details", "LB4 Details sheet", "Library", "") { BookDetailsDemo() },
    DemoScreen("LB4-rename", "LB4 Rename dialog", "Library", "") { RenameDemo(over = false) },
    DemoScreen("LB4-rename-over", "LB4 Rename, title too long", "Library", "") { RenameDemo(over = true) },
    DemoScreen("LB5-remove-removing", "LB5 Removing (button shows progress)", "Library", "") {
        RemoveDemo(removing = true)
    },
    DemoScreen("RD1-paused", "RD1 Ready (paused)", "Reader", "") { ReaderDemo(PlayButtonState.Play) },
    DemoScreen("RD1-error-repeated", "RD1 Page failed three times (suggests Text view)", "Reader", "") {
        ReaderErrorDemo(failures = 3)
    },
    DemoScreen("RD2-paused", "RD2 Text view, paused (fill, no underline)", "Reader", "") {
        TextViewDemo(PlayButtonState.Play)
    },
    DemoScreen("RD2-pressed", "RD2 Tap to read, sentence pressed", "Reader", "") {
        TextViewDemo(PlayButtonState.Pause, fakeText(pressed = PRESSED_ID))
    },
    DemoScreen("RD2-font14", "RD2 Text size 14 sp", "Reader", "") {
        TextViewDemo(PlayButtonState.Pause, fakeText(TEXT_SIZE_MIN))
    },
    DemoScreen("RD2-font32", "RD2 Text size 32 sp", "Reader", "") {
        TextViewDemo(PlayButtonState.Pause, fakeText(TEXT_SIZE_MAX))
    },
    DemoScreen("RD2-scan", "RD2 Scanned page skipped (divider)", "Reader", "") {
        TextViewDemo(PlayButtonState.Pause, fakeText(scan = true))
    },
    DemoScreen("RD2-scan-only", "RD2 Scan-only book (E-IMP-04)", "Reader", "") { ScanOnlyTextDemo() },
    DemoScreen("RD2-textsize-default", "RD2 Text size sheet at 18 sp", "Reader", "") {
        TextSizeDemo(TEXT_SIZE_DEFAULT)
    },
    DemoScreen("PL1-finished", "PL1 Finished, on the Library", "Player", "") { MiniPlayerFinishedDemo() },
    DemoScreen("PL1-hidden", "PL1 Hidden (no book loaded)", "Player", "") { MiniPlayerHiddenDemo() },
    DemoScreen("PL2-restart", "PL2 Start again from the beginning?", "Player", "") { FinishedDemo(restart = true) },
    DemoScreen("PL3-ahead-short", "PL3 Above the limit, wait 2 s or less (no wait shown)", "Player", "") {
        SpeedDemo(speedAhead.copy(speed = 1.5f, waitSeconds = 2))
    },
    DemoScreen("PL3-ahead-minutes", "PL3 Above the limit, a wait of minutes", "Player", "") {
        SpeedDemo(speedAhead.copy(speed = 2.5f, waitSeconds = 130))
    },
    DemoScreen("PL4-off-remembered", "PL4 Off, last preset (30 min) highlighted", "Player", "") {
        SleepTimerDemo(SleepTimerState.Off(TimerPreset.Minutes(30)))
    },
    DemoScreen("PL4-chapter", "PL4 Running to the end of chapter 4", "Player", "") {
        SleepTimerDemo(SleepTimerState.UntilChapterEnd(4))
    },
    DemoScreen("PL4-chip-chapter", "PL4 Reader chip, end of chapter", "Player", "") { ChapterTimerReaderDemo() },
    DemoScreen("VO1-phone-only", "VO1 First run: phone voice, Natural to download", "Voices", "") {
        VoicesScreen(voicesPhoneOnly, VoicesActions())
    },
    DemoScreen("VO1-ahead-only", "VO1 Natural installed, prepares ahead only", "Voices", "") {
        VoicesScreen(voicesAheadOnly, VoicesActions())
    },
    DemoScreen("VO1-failed", "VO1 Natural paused after a problem", "Voices", "") {
        VoicesScreen(voicesFailed, VoicesActions())
    },
    DemoScreen("VO2-paused", "VO2 Download paused", "Voices", "") {
        VoiceDownloadScreen(downloadPaused, VoiceDownloadActions())
    },
    DemoScreen("VO2-verifying", "VO2 Checking the file", "Voices", "") {
        VoiceDownloadScreen(downloadVerifying, VoiceDownloadActions())
    },
    DemoScreen("VO2-damaged", "VO2 Damaged file, trying the next mirror", "Voices", "") {
        VoiceDownloadScreen(downloadDamaged, VoiceDownloadActions())
    },
    DemoScreen("VO3-ahead-only", "VO3 Result, prepares ahead only", "Voices", "") {
        VoiceDownloadScreen(testAheadOnly, VoiceDownloadActions())
    },
    DemoScreen("VO3-cooling", "VO3 Phone hot, test waits", "Voices", "") {
        VoiceDownloadScreen(testCooling, VoiceDownloadActions())
    },
    DemoScreen("VO3-starting", "VO3 The voice starts, before the test", "Voices", "") {
        VoiceDownloadScreen(testStartingVoice, VoiceDownloadActions())
    },
    DemoScreen("VO3-waiting", "VO3 A natural voice reads, test waits", "Voices", "") {
        VoiceDownloadScreen(testWaitingToTest, VoiceDownloadActions())
    },
    DemoScreen("ST1-all-on", "ST1 Phone voice, Dark, every switch on", "Settings", "") {
        SettingsScreen(settingsAllOn, SettingsActions())
    },
    DemoScreen("ST2-empty-cache", "ST2 Nothing to clear", "Settings", "") {
        StorageScreen(storageEmptyCache, StorageActions())
    },
    DemoScreen("ST2-no-voice", "ST2 Voice removed", "Settings", "") { StorageScreen(storageNoVoice, StorageActions()) },
    DemoScreen("ST2-remove", "ST2 Remove the natural voice", "Settings", "") { RemoveVoiceDemo() },
    DemoScreen("ST3-two-days", "ST3 Two days of log", "Settings", "") {
        DiagnosticsScreen(diagnosticsTwoDays, DiagnosticsActions())
    },
    DemoScreen("ST3-sharing", "ST3 Sharing", "Settings", "") {
        DiagnosticsScreen(diagnosticsSharing, DiagnosticsActions())
    },
    DemoScreen("ST3-cleared", "ST3 Cleared", "Settings", "") { DiagnosticsClearedDemo() },
    DemoScreen("ST4-no-browser", "ST4 No browser for a link", "Settings", "") { AboutNoBrowserDemo() },
    DemoScreen("ST5-detail", "ST5 One licence's full text", "Settings", "") {
        LicenceScreen(fakeLicences()[1], {})
    },
    DemoScreen("ON-U3-03-scan", "Onboarding: first PDF is a scan", "Onboarding (U3 flow)", "") {
        FirstImportDemo(scan = true)
    },
    DemoScreen("ON-U3-06-untested", "Onboarding: offer before a speed test", "Onboarding (U3 flow)", "") {
        FirstRunReaderDemo(step6Untested)
    },
    DemoScreen("SH3-dialogs-no-space", "SH3 E-STO-02: Open storage, Not now", "Shared states", "") {
        DialogScreenDemo(noSpaceDialog)
    },
)

internal fun findScreen(code: String): DemoScreen? =
    DemoScreens.byCode(code) ?: (devScreens + routeScreens + miniPlayerScreens + stateScreens).find { it.code == code }

/**
 * A drawer of view options, overrides and every screen code; the chosen screen fills the window
 * behind it. Back opens the drawer again.
 */
@Composable
fun DebugMenu(overrides: DebugDevOverrides, start: MenuLaunch) {
    var screen by remember { mutableStateOf(start.screen?.let(::findScreen)) }
    var theme by remember { mutableStateOf(start.theme) }
    var fontScale by remember { mutableFloatStateOf(start.fontScale) }
    val drawer = rememberDrawerState(if (screen == null) DrawerValue.Open else DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val dark = when (theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    BackHandler(enabled = drawer.isClosed) { scope.launch { drawer.open() } }

    AudioReaderTheme(darkTheme = dark) {
        ModalNavigationDrawer(
            drawerState = drawer,
            drawerContent = {
                ModalDrawerSheet {
                    val state by overrides.state.collectAsState()
                    LazyColumn(Modifier.testTag(DRAWER_TAG)) {
                        item { Heading(R.string.debug_menu_title) }
                        viewOptions(theme, { theme = it }, fontScale, { fontScale = it })
                        overrideControls(state, overrides)
                        screenList(devScreens + routeScreens + miniPlayerScreens + DemoScreens.all + stateScreens) {
                            screen = it
                            scope.launch { drawer.close() }
                        }
                    }
                }
            },
        ) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val current = screen
                    when {
                        current == null -> Placeholder(null)
                        current.content != null -> key(current.code) { current.content.invoke() }
                        else -> Placeholder(current)
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Options(label: Int, options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = Spacing.space4, top = Spacing.space2),
    )
    FlowRow(
        Modifier.padding(horizontal = Spacing.space4),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        options.forEach { (name, value) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(name) })
        }
    }
}

private fun LazyListScope.viewOptions(
    theme: ThemeMode,
    onTheme: (ThemeMode) -> Unit,
    fontScale: Float,
    onFontScale: (Float) -> Unit,
) {
    item { Heading(R.string.debug_menu_view) }
    item { Options(R.string.debug_menu_theme, ThemeMode.entries.map { it.name to it }, theme, onTheme) }
    item { Options(R.string.debug_menu_font_scale, FONT_SCALES.map { "${it}x" to it }, fontScale, onFontScale) }
}

private fun LazyListScope.overrideControls(state: DevOverrideState, overrides: DebugDevOverrides) {
    item { Heading(R.string.debug_menu_overrides) }
    item {
        val options = listOf<Pair<String, Double?>>("Real engine" to null) + FAKE_R.map { "Fake R $it" to it }
        Options(R.string.debug_menu_fake_synth, options, state.fakeSynthRealTimeFactor) { r ->
            overrides.update { it.copy(fakeSynthRealTimeFactor = r) }
        }
    }
    item {
        Options(R.string.debug_menu_thermal, THERMAL, state.thermalStatus) { t ->
            overrides.update { it.copy(thermalStatus = t) }
        }
    }
    item {
        SwitchRow(stringResource(R.string.debug_menu_force_32bit), state.force32Bit, { on ->
            overrides.update { it.copy(force32Bit = on) }
        })
    }
    item {
        SwitchRow(stringResource(R.string.debug_menu_force_low_ram), state.forceLowRam, { on ->
            overrides.update { it.copy(forceLowRam = on) }
        })
    }
    item {
        val options = listOf(0, 1, 2).map { "+$it" to it }
        Options(R.string.debug_menu_pipeline_bump, options, state.pipelineVersionBump) { b ->
            overrides.update { it.copy(pipelineVersionBump = b) }
        }
    }
    item {
        val offsets = listOf(0.minutes, 5.minutes, 1.hours, 1.days).map { it.inWholeMilliseconds }
        val names = listOf("Real time", "+5 min", "+1 h", "+1 day")
        Options(R.string.debug_menu_clock, names.zip(offsets), state.clockOffsetMillis) { o ->
            overrides.update { it.copy(clockOffsetMillis = o) }
        }
    }
    item {
        Options(R.string.debug_menu_zone, ZONES.map { (it ?: "Phone's zone") to it }, state.zoneId) { z ->
            overrides.update { it.copy(zoneId = z) }
        }
    }
    item { HorizontalDivider(Modifier.padding(top = Spacing.space3)) }
}

private fun LazyListScope.screenList(screens: List<DemoScreen>, onOpen: (DemoScreen) -> Unit) {
    screens.groupBy { it.group }.forEach { (group, inGroup) ->
        item(key = "group-$group") {
            Text(
                group,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(start = Spacing.space4, top = Spacing.space4, bottom = Spacing.space1)
                    .semantics { heading() },
            )
        }
        items(inGroup, key = { it.code }) { screen ->
            Text(
                "${screen.code}  ${screen.title}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(screen) }
                    .padding(horizontal = Spacing.space4, vertical = Spacing.space3)
                    .testTag("screen-${screen.code}"),
            )
        }
    }
}

/** What a screen shows until Phase 3 builds it. */
@Composable
private fun Placeholder(screen: DemoScreen?) {
    ContentColumn(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(Spacing.space4), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                val heading = screen?.code ?: stringResource(R.string.debug_menu_pick)
                Text(
                    heading,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag(PLACEHOLDER_TAG),
                )
                if (screen != null) {
                    Text(screen.title, style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.debug_menu_not_built), style = MaterialTheme.typography.labelLarge)
                    Text(screen.note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

const val DRAWER_TAG = "debug-drawer"
const val PLACEHOLDER_TAG = "debug-placeholder"
private val FONT_SCALES = listOf(1f, 1.3f, 2f)
private val FAKE_R = listOf(0.6, 1.0, 1.5, 3.0)
private val ZONES = listOf(null, "UTC", "Asia/Kolkata", "America/Los_Angeles")
// Plain ints copied in at compile time; on API 28 they only stand in for what API 29+ would report.
@SuppressLint("InlinedApi")
private val THERMAL: List<Pair<String, Int?>> = listOf(
    "Real" to null,
    "None" to PowerManager.THERMAL_STATUS_NONE,
    "Light" to PowerManager.THERMAL_STATUS_LIGHT,
    "Moderate" to PowerManager.THERMAL_STATUS_MODERATE,
    "Severe" to PowerManager.THERMAL_STATUS_SEVERE,
    "Critical" to PowerManager.THERMAL_STATUS_CRITICAL,
)
