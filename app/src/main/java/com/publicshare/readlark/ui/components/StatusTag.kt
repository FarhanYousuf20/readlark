// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.TagTextStyle

/**
 * DESIGN_SYSTEM.md › Status tag: read-only. Live is `success` with a check, Prepares ahead is
 * `warning` with a clock, Unavailable is `danger` with an info icon. Always icon plus words.
 */
@Composable
fun StatusTag(kind: StatusTagKind, text: String, modifier: Modifier = Modifier) {
    val (color, icon) = when (kind) {
        StatusTagKind.Live -> AppTheme.extended.success to AppIcon.Check
        StatusTagKind.Ahead -> AppTheme.extended.warning to AppIcon.Schedule
        StatusTagKind.Unavailable -> MaterialTheme.colorScheme.error to AppIcon.Info
    }
    val shape = RoundedCornerShape(Dimens.tagRadius)
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .heightIn(min = ComponentDimens.tagHeight)
            .border(ComponentDimens.hairline, color, shape)
            .padding(horizontal = Spacing.space2),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon.res),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(ComponentDimens.iconTag),
        )
        Text(text, style = TagTextStyle, color = color)
    }
}
