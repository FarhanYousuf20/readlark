// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppBottomSheet
import com.publicshare.readlark.ui.components.AppDialog
import com.publicshare.readlark.ui.components.OutlineButton

/** The sheet title, also the label of the button that opens it on a placeholder. */
@StringRes
fun SheetRoute.title(): Int = when (this) {
    is SheetRoute.BookActions -> R.string.sheet_book_actions
    is SheetRoute.RemoveConfirm -> R.string.sheet_remove
    is SheetRoute.BookDetails -> R.string.book_details_caption
    is SheetRoute.Rename -> R.string.rename_title
    SheetRoute.Speed -> R.string.sheet_speed
    SheetRoute.SleepTimer -> R.string.sheet_sleep_timer
    SheetRoute.TextSize -> R.string.sheet_text_size
}

/**
 * Shows [sheet] over its screen: a bottom sheet, or for [SheetRoute.RemoveConfirm] the LB5
 * dialog. [onChange] replaces it (Remove in Book actions opens the confirm) or, with null, closes it.
 * Placeholder content until Phase 3 builds each sheet.
 */
@Composable
fun SheetHost(sheet: SheetRoute?, onChange: (SheetRoute?) -> Unit) {
    when (sheet) {
        null -> Unit
        is SheetRoute.RemoveConfirm -> AppDialog(
            title = stringResource(sheet.title()),
            message = stringResource(R.string.placeholder_not_built),
            confirmLabel = stringResource(R.string.placeholder_remove),
            onConfirm = { onChange(null) },
            onDismissRequest = { onChange(null) },
            dismissLabel = stringResource(R.string.placeholder_cancel),
            destructive = true,
        )
        else -> AppBottomSheet(
            title = stringResource(sheet.title()),
            closeLabel = stringResource(R.string.placeholder_close),
            onDismiss = { onChange(null) },
        ) {
            Text(
                stringResource(R.string.placeholder_not_built),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // The e2e tests find which sheet is open by this tag (a sheet is its own window).
                modifier = Modifier
                    .semantics { testTagsAsResourceId = true }
                    .testTag("sheet-" + SheetRoute.encode(sheet).substringBefore(':')),
            )
            if (sheet is SheetRoute.BookActions) {
                OutlineButton(
                    stringResource(R.string.placeholder_remove),
                    { onChange(SheetRoute.RemoveConfirm(sheet.docSha)) },
                )
            }
        }
    }
}
