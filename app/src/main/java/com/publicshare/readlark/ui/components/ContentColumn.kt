// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.publicshare.readlark.ui.theme.Dimens

/**
 * Screen content at full width on phones, capped at `content-max` (600 dp) and centred on tablets
 * and foldables (DESIGN_SYSTEM.md "Space, shape and elevation"). [modifier] applies to the outer,
 * full-width box (scrolling, insets, background); [contentModifier] to the capped column.
 */
@Composable
fun ContentColumn(
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = Dimens.contentMax).fillMaxWidth().then(contentModifier),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}
