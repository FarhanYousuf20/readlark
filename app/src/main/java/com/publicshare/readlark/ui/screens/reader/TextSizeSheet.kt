// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppBottomSheet
import com.publicshare.readlark.ui.components.SheetAction
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import com.publicshare.readlark.ui.components.TextSizeSlider

/**
 * RD2 Text size (F07), from the overflow menu: the size in `title-lg` beside the heading, the
 * 14 to 32 sp slider, then "Reset to 18" and Done. The text behind the sheet follows the slider,
 * so it is its own preview. One setting for the whole app.
 */
/** Tag of the text size sheet's slider: the e2e tests' sign that this sheet is open. */
const val TEXT_SIZE_SHEET_TAG = "sheet-text-size"

@Composable
fun TextSizeSheet(size: Int, events: TextSizeEvents) {
    AppBottomSheet(
        stringResource(R.string.text_size_title),
        stringResource(R.string.action_done),
        events.onDone,
        trailing = { TextSizeValue(size) },
        secondary = SheetAction(stringResource(R.string.text_size_reset, TEXT_SIZE_DEFAULT), events.onReset),
        closeIsPrimary = true,
    ) {
        // The e2e tests find which sheet is open by this tag (a sheet is its own window).
        val tag = Modifier.semantics { testTagsAsResourceId = true }.testTag(TEXT_SIZE_SHEET_TAG)
        TextSizeSlider(size, events.onSize, tag)
    }
}

/** "24 sp" at the heading's end; TalkBack hears it from the slider instead. */
@Composable
fun RowScope.TextSizeValue(size: Int) {
    Text(
        stringResource(R.string.text_size_value, size),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.alignByBaseline().clearAndSetSemantics {},
    )
}
