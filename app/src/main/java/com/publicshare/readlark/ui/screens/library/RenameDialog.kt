// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppTextField
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.screens.paste.OverLimit
import com.publicshare.readlark.ui.theme.Spacing

/** F02: a book's title is 1 to 120 characters. */
const val TITLE_MAX = 120

/** True if [title], trimmed, is a title F02 allows. */
fun isValidTitle(title: String): Boolean = title.trim().length in 1..TITLE_MAX

/**
 * LB4 Rename (F02; owner, 4 Dec 2026): the title in one field, prefilled, with Save and Cancel.
 * Save is off while the trimmed title is empty or over 120 characters; over the limit the field
 * and a "Too long by n characters" line turn `warning`, as on LB3. The text survives rotation and
 * process death.
 */
@Composable
fun RenameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val save = { onSave(text.trim()) }
        RenameCard(text, { text = it }, save, onDismiss, Modifier.padding(horizontal = Spacing.space6))
    }
}

/** The dialog's card, without its window (the debug menu draws it over a scrim). */
@Composable
fun RenameCard(
    text: String,
    onText: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val over = (text.trim().length - TITLE_MAX).coerceAtLeast(0)
    DialogCard(
        title = stringResource(R.string.rename_title),
        message = null,
        confirmLabel = stringResource(R.string.action_save),
        onConfirm = onSave,
        onDismiss = onDismiss,
        modifier = modifier,
        dismissLabel = stringResource(R.string.action_cancel),
        confirmEnabled = isValidTitle(text),
    ) {
        Column {
            AppTextField(
                text,
                onText,
                label = stringResource(R.string.rename_field),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = over > 0,
            )
            if (over > 0) OverLimit(over, Modifier.padding(top = Spacing.space2))
        }
    }
}
