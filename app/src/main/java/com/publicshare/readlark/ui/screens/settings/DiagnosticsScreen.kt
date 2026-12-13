// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.components.SectionLabel
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.screens.shared.DiagnosticsEmpty
import com.publicshare.readlark.ui.screens.shared.EmptyScreen
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed

/**
 * One line of ST3's readable summary (F10): the [time], the [event] in plain words and its key
 * numbers in [detail]. Built from the ring log, which never holds titles, file names or text; a
 * document appears only as its 8-character hash.
 */
@Immutable
data class LogLine(val time: String, val event: String, val detail: String)

/** One day of the log, newest first. [day] is its label ("Today", "Yesterday", "2 Dec"). */
@Immutable
data class LogDay(val day: String, val lines: List<LogLine>)

/** ST3: the last 7 days, newest first; the log's size and event count; and whether it is sharing. */
@Immutable
data class DiagnosticsUiState(
    val days: List<LogDay>,
    val sizeMb: Double,
    val events: Int,
    val sharing: Boolean = false,
)

/** ST3 events. Share writes a .txt and opens the system share sheet; Clear deletes at once (F10). */
@Immutable
data class DiagnosticsActions(
    val onBack: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onClear: () -> Unit = {},
)

/**
 * ST3 Diagnostics (F10): the intro, the log in a card (grouped by day, a day label only when there
 * is more than one day), the size and privacy line, then Share diagnostics and Clear. With nothing
 * logged it is SH2's quiet empty state. Share is the only way data leaves the phone.
 */
@Composable
fun DiagnosticsScreen(state: DiagnosticsUiState, actions: DiagnosticsActions, modifier: Modifier = Modifier) {
    if (state.days.all { it.lines.isEmpty() }) {
        EmptyScreen(DiagnosticsEmpty, actions.onBack, modifier)
        return
    }
    val colors = MaterialTheme.colorScheme
    ContentColumn(modifier.fillMaxSize().background(colors.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.diagnostics_title), onBack = actions.onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.space4, end = Spacing.space4, bottom = Spacing.space4),
        ) {
            Text(
                stringResource(R.string.diagnostics_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.space3),
            )
            val days = state.days.filter { it.lines.isNotEmpty() }
            days.forEach { day ->
                if (days.size > 1) SectionLabel(day.day, Modifier.offset(x = -Spacing.space4)) // its own 16 dp inset
                LogCard(day.lines)
            }
            Text(
                pluralStringResource(R.plurals.diagnostics_footer, state.events, number(state.sizeMb), state.events),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.space3),
            )
            DiagnosticsButtons(state.sharing, actions, Modifier.padding(top = Spacing.space4))
        }
    }
}

@Composable
private fun LogCard(lines: List<LogLine>) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(ComponentDimens.hairline, colors.outlineVariant),
    ) {
        Column(Modifier.padding(vertical = Spacing.space1)) {
            lines.forEach { line ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = ComponentDimens.listRowMinHeight)
                        .padding(horizontal = Spacing.space4, vertical = Spacing.space2)
                        .semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.diagnostics_entry, line.time, line.event),
                        style = MaterialTheme.typography.bodyMedium.untrimmed(),
                        color = colors.onBackground,
                    )
                    Text(
                        line.detail,
                        style = MaterialTheme.typography.bodySmall.untrimmed(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Share diagnostics fills the row beside Clear; at 130% text and above they stack. */
@Composable
private fun DiagnosticsButtons(sharing: Boolean, actions: DiagnosticsActions, modifier: Modifier) {
    val share = stringResource(R.string.action_share_diagnostics)
    val clear = stringResource(R.string.action_clear)
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            PrimaryButton(share, actions.onShare, Modifier.fillMaxWidth(), icon = AppIcon.Share, busy = sharing)
            TextLinkButton(clear, actions.onClear, Modifier.padding(top = Spacing.space2), enabled = !sharing)
        }
    } else {
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryButton(share, actions.onShare, Modifier.weight(1f), icon = AppIcon.Share, busy = sharing)
            TextLinkButton(clear, actions.onClear, enabled = !sharing)
        }
    }
}

private const val STACK_FONT_SCALE = 1.3f
