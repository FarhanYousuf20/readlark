// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.ActionRow
import com.publicshare.readlark.ui.components.AppBottomSheet
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.CoverTile
import com.publicshare.readlark.ui.components.DetailRow
import com.publicshare.readlark.ui.components.sheetBleed

/** LB4: the book the sheet is about; [meta] is already worded ("312 pages · 4.2 MB · added 1 Dec"). */
@Immutable
data class BookActionsUiState(val docSha: String, val title: String, val meta: String, val cover: BookCover)

/** LB4 events: each closes the sheet; Remove opens LB5's dialog. */
@Immutable
data class BookActionsEvents(
    val onRename: () -> Unit = {},
    val onDetails: () -> Unit = {},
    val onRemove: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * LB4 Book actions (F02): the cover, title and meta line as the sheet's heading, then three actions
 * only: Rename, Details, Remove from library (`danger`). Long-press on a row opens it.
 */
@Composable
fun BookActionsSheet(state: BookActionsUiState, events: BookActionsEvents, contentTag: String? = null) {
    AppBottomSheet(
        title = state.title,
        closeLabel = stringResource(R.string.action_close),
        onDismiss = events.onDismiss,
        supporting = state.meta,
        leading = { CoverTile(state.cover) },
    ) { Tagged(contentTag) { BookActionsContent(events) } }
}

/** [content] as is, or in a full-width column tagged for the e2e tests (a sheet is its own window). */
@Composable
private fun ColumnScope.Tagged(tag: String?, content: @Composable ColumnScope.() -> Unit) {
    if (tag == null) {
        content()
    } else {
        Column(
            Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag(tag),
            content = content,
        )
    }
}

/** The three rows, running to the sheet's edges. Shared with the debug menu's drawn sheet. */
@Composable
fun ColumnScope.BookActionsContent(events: BookActionsEvents) {
    Column(Modifier.sheetBleed()) {
        ActionRow(AppIcon.Edit, stringResource(R.string.book_action_rename), events.onRename)
        ActionRow(AppIcon.Info, stringResource(R.string.book_action_details), events.onDetails)
        ActionRow(AppIcon.Delete, stringResource(R.string.book_action_remove), events.onRemove, danger = true)
    }
}

/** LB4 Details: label and value pairs, already worded by the caller (F02 plus the LB4 spec's rows). */
@Immutable
data class BookDetailsUiState(val title: String, val rows: List<Pair<String, String>>)

@Composable
fun BookDetailsSheet(state: BookDetailsUiState, onDismiss: () -> Unit, contentTag: String? = null) {
    AppBottomSheet(
        title = state.title,
        closeLabel = stringResource(R.string.action_close),
        onDismiss = onDismiss,
        supporting = stringResource(R.string.book_details_caption),
    ) { Tagged(contentTag) { BookDetailsContent(state) } }
}

@Composable
fun BookDetailsContent(state: BookDetailsUiState) {
    state.rows.forEach { (label, value) -> DetailRow(label, value) }
}
