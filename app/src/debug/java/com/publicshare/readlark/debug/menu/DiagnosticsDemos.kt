// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppSnackbar
import com.publicshare.readlark.ui.screens.settings.DiagnosticsActions
import com.publicshare.readlark.ui.screens.settings.DiagnosticsScreen
import com.publicshare.readlark.ui.screens.settings.DiagnosticsUiState
import com.publicshare.readlark.ui.screens.settings.LogDay
import com.publicshare.readlark.ui.screens.settings.LogLine
import com.publicshare.readlark.ui.theme.Spacing

private const val LOG_MB = 1.2
private const val LOG_EVENTS = 214

private val today = LogDay(
    "Today",
    listOf(
        LogLine("12:04", "First audio", "420 ms · Natural · from cache"),
        LogLine("11:58", "Speed changed", "1.0x to 1.2x · Live"),
        LogLine("09:12", "Voice download", "Done · 351 MB · mirror 1"),
    ),
)

/** ST3-diagnostics: the mockup's three lines, 1.2 MB, 214 events. */
internal val diagnostics = DiagnosticsUiState(listOf(today), LOG_MB, LOG_EVENTS)

/** ST3: two days, so each gets its label; a document shows only as its hash. */
internal val diagnosticsTwoDays = diagnostics.copy(
    days = listOf(
        today,
        LogDay(
            "Yesterday",
            listOf(
                LogLine("22:41", "Stall", "3.8 s · buffer 0 s · thermal moderate"),
                LogLine("22:30", "Book opened", "doc 3f9a1c07 · 312 pages · text found"),
            ),
        ),
    ),
)

/** ST3: sharing, the button shows its progress while the .txt is written. */
internal val diagnosticsSharing = diagnostics.copy(sharing = true)

/** ST3: after Clear, the empty state with F10's snackbar. */
@Composable
internal fun DiagnosticsClearedDemo() {
    Box(Modifier.fillMaxSize()) {
        DiagnosticsScreen(DiagnosticsUiState(emptyList(), 0.0, 0), DiagnosticsActions())
        AppSnackbar(
            stringResource(R.string.diagnostics_cleared),
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2),
        )
    }
}
