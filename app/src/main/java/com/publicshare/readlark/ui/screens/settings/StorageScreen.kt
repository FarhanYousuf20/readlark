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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.LegendDot
import com.publicshare.readlark.ui.components.StorageBar
import com.publicshare.readlark.ui.components.StoragePart
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed
import java.util.Locale

/**
 * ST2: the natural voice's size in MB (null once removed), the listening cache, the books and how
 * many, the phone's free space in GB, and whether the cache is being cleared right now.
 */
@Immutable
data class StorageUiState(
    val voiceMb: Double?,
    val cacheMb: Double,
    val booksMb: Double,
    val books: Int,
    val freeGb: Double,
    val clearing: Boolean = false,
)

/** ST2 events. Remove asks first (the caller shows the dialog); Clear needs no dialog (F09). */
@Immutable
data class StorageActions(
    val onBack: () -> Unit = {},
    val onRemoveVoice: () -> Unit = {},
    val onDownloadVoice: () -> Unit = {},
    val onClearCache: () -> Unit = {},
)

/**
 * ST2 Storage (F09): what the app stores and the action for each. A card with the total over a
 * stacked bar and the phone's free space; then the natural voice (Remove, or Download once
 * removed), the listening cache (Clear; disabled at 0 MB or while clearing) and the books.
 */
@Composable
fun StorageScreen(state: StorageUiState, actions: StorageActions, modifier: Modifier = Modifier) {
    val voiceColor = MaterialTheme.colorScheme.primary
    val cacheColor = AppTheme.extended.progress
    val booksColor = AppTheme.extended.cover3
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.storage_title), onBack = actions.onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            TotalCard(
                state,
                listOf(
                    StoragePart(state.voiceMb ?: 0.0, voiceColor),
                    StoragePart(state.cacheMb, cacheColor),
                    StoragePart(state.booksMb, booksColor),
                ),
            )
            val voice = state.voiceMb
            StorageRow(
                voiceColor,
                stringResource(R.string.storage_voice),
                if (voice != null) mb(voice) else stringResource(R.string.storage_voice_not_installed),
                if (voice != null) stringResource(R.string.action_remove) else stringResource(R.string.action_download),
                if (voice != null) actions.onRemoveVoice else actions.onDownloadVoice,
                Modifier.padding(top = Spacing.space2),
            )
            StorageRow(
                cacheColor,
                stringResource(R.string.storage_cache),
                stringResource(R.string.storage_cache_detail, number(state.cacheMb)),
                stringResource(R.string.action_clear),
                actions.onClearCache,
                enabled = state.cacheMb > 0 && !state.clearing,
            )
            StorageRow(
                booksColor,
                stringResource(R.string.storage_books),
                pluralStringResource(R.plurals.storage_books_detail, state.books, number(state.booksMb), state.books),
            )
            Text(
                stringResource(R.string.storage_cache_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space2),
            )
        }
    }
}

/** "Readlark uses" over the total in `title-lg`, the stacked bar, then the free space. */
@Composable
private fun TotalCard(state: StorageUiState, parts: List<StoragePart>) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier
            .fillMaxWidth()
            .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space1)
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(ComponentDimens.hairline, colors.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.space4)) {
            Text(
                stringResource(R.string.storage_uses),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                mb((state.voiceMb ?: 0.0) + state.cacheMb + state.booksMb),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
            )
            StorageBar(parts, Modifier.padding(top = Spacing.space3, bottom = Spacing.space2))
            Text(
                stringResource(R.string.storage_free, state.freeGb),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** A dot, the name in `body` over its muted size, and the row's action if it has one. */
@Composable
private fun StorageRow(
    color: Color,
    name: String,
    detail: String,
    action: String? = null,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = ComponentDimens.listRowMinHeight)
            .padding(start = Spacing.space4, end = Spacing.space2, top = Spacing.space2, bottom = Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            ) {
                LegendDot(color)
                Text(name, style = MaterialTheme.typography.bodyMedium.untrimmed(), color = colors.onBackground)
            }
            Text(detail, style = MaterialTheme.typography.bodySmall.untrimmed(), color = colors.onSurfaceVariant)
        }
        if (action != null) TextLinkButton(action, onAction, enabled = enabled)
    }
}

/** F09: MB with one decimal under 10 MB, whole MB above; nothing is "0 MB" (ST2). */
@Composable
internal fun mb(value: Double): String = stringResource(R.string.storage_mb, number(value))

internal fun number(mb: Double): String = when {
    mb <= 0.0 -> "%d".format(Locale.getDefault(), 0)
    mb < ONE_DECIMAL_BELOW -> "%.1f".format(Locale.getDefault(), mb)
    else -> "%d".format(Locale.getDefault(), Math.round(mb))
}

private const val ONE_DECIMAL_BELOW = 10.0
