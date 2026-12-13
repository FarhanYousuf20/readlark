// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.paste

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppDialog
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTextField
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing
import java.text.NumberFormat

/** From this font scale "Save and listen" leaves the bar (as the Library's voice chip does). */
private const val SAVE_IN_BAR_MAX_SCALE = 1.3f

/** F01 Paste limit: above this the Save button is disabled. */
const val PASTE_LIMIT = 500_000

/** F01 Paste title: the first line, trimmed to this many characters, until the user types one. */
const val PASTE_TITLE_MAX = 60

/**
 * LB3: [title] is what the Title field shows; [saving] while the text is being cleaned and stored;
 * [confirmDiscard] while "Discard this text?" is open (Back with unsaved text).
 */
@Immutable
data class PasteUiState(
    val title: String = "",
    val text: String = "",
    val saving: Boolean = false,
    val confirmDiscard: Boolean = false,
) {
    val over: Int get() = (text.length - PASTE_LIMIT).coerceAtLeast(0)
    val canSave: Boolean get() = text.isNotBlank() && over == 0 && !saving
}

/** F01: the default title is the first non-blank line, trimmed to [PASTE_TITLE_MAX] characters. */
fun defaultPasteTitle(text: String): String =
    text.lineSequence().map(String::trim).firstOrNull(String::isNotEmpty).orEmpty().take(PASTE_TITLE_MAX).trimEnd()

/**
 * LB3 events. [onBack] is the bar's Back and the system Back; the caller leaves at once when there
 * is no text, or sets [PasteUiState.confirmDiscard]. [onDiscard] leaves; [onKeepEditing] closes it.
 */
@Immutable
data class PasteActions(
    val onTitle: (String) -> Unit = {},
    val onText: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onKeepEditing: () -> Unit = {},
)

/**
 * LB3 Paste text (F01): Back, the title, then "Save and listen" in the bar; a one-line Title field
 * and the Text field filling the rest; under it "Saved on this phone only" and the count. Over the
 * limit the field and the line turn `warning`, with an icon and "Too long by n characters", and
 * Save is disabled; TalkBack reads the line when it appears. From 1.3x font scale Save moves under
 * the count line at full width, so the bar keeps room for its title.
 */
@Composable
fun PasteTextScreen(state: PasteUiState, actions: PasteActions, modifier: Modifier = Modifier) {
    val textFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { textFocus.requestFocus() }
    BackHandler(onBack = actions.onBack)
    if (state.confirmDiscard) {
        AppDialog(
            title = stringResource(R.string.paste_discard_title),
            message = stringResource(R.string.paste_discard_message),
            confirmLabel = stringResource(R.string.action_discard),
            onConfirm = actions.onDiscard,
            onDismissRequest = actions.onKeepEditing,
            dismissLabel = stringResource(R.string.action_keep_editing),
            destructive = true,
        )
    }
    val saveInBar = LocalDensity.current.fontScale < SAVE_IN_BAR_MAX_SCALE
    val save = @Composable { m: Modifier ->
        PrimaryButton(
            stringResource(R.string.action_save_and_listen),
            actions.onSave,
            m,
            enabled = state.canSave,
            busy = state.saving,
        )
    }
    ContentColumn(modifier.fillMaxSize(), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.paste_title), onBack = actions.onBack) {
            if (saveInBar) save(Modifier.padding(end = Spacing.space2))
        }
        Column(
            Modifier
                .weight(1f)
                .navigationBarsPadding()
                .imePadding() // edge to edge, the keyboard would cover the field and Save (audit UI-09)
                .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space2, bottom = Spacing.space3),
            verticalArrangement = Arrangement.spacedBy(Spacing.space3),
        ) {
            AppTextField(
                state.title,
                actions.onTitle,
                stringResource(R.string.paste_field_title),
                singleLine = true,
            )
            AppTextField(
                state.text,
                actions.onText,
                stringResource(R.string.paste_field_text),
                Modifier.weight(1f).focusRequester(textFocus),
                placeholder = stringResource(R.string.paste_hint),
                isError = state.over > 0,
                expand = true,
            )
            if (state.over > 0) OverLimit(state.over) else CountLine(state.text.length)
            if (!saveInBar) save(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CountLine(count: Int) {
    val format = numberFormat()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        Text(
            stringResource(R.string.paste_local_only),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
        Text(
            stringResource(R.string.paste_count, format.format(count), format.format(PASTE_LIMIT)),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            textAlign = TextAlign.End,
        )
    }
}

/** "Too long by n characters" in `warning` with its icon, announced politely (LB3; LB4 Rename). */
@Composable
internal fun OverLimit(over: Int, modifier: Modifier = Modifier) {
    val warning = AppTheme.extended.warning
    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.chipIconGap),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(painterResource(AppIcon.Error.res), null, Modifier.size(ComponentDimens.inlineIcon), tint = warning)
        Text(
            pluralStringResource(R.plurals.paste_too_long, over, numberFormat().format(over)),
            style = MaterialTheme.typography.bodySmall,
            color = warning,
        )
    }
}

/** Grouped digits in the phone's language ("12,400"); `:app` copy, so the locale is right here. */
@Composable
private fun numberFormat(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }
}
