// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.SectionTextStyle
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed

/**
 * DESIGN_SYSTEM.md › Section label (ST1 `.sec`): a group's name in `primary`, caption size, Bold,
 * 20 dp above and 4 dp below, 16 dp from the edge. A heading for TalkBack's heading navigation.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = SectionTextStyle,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(
                start = Spacing.space4,
                end = Spacing.space4,
                top = Spacing.space4 + Spacing.space1,
                bottom = Spacing.space1,
            )
            .semantics { heading() },
    )
}

/**
 * DESIGN_SYSTEM.md › Settings row (ST1 `.li`): a 24 dp icon, the title in `body` over an optional
 * muted `caption`, then a chevron, or the current [value] in muted `label` for a row that opens a
 * sheet. At least 56 dp tall, 16 dp side padding; the whole row is the button.
 */
@Composable
fun NavRow(
    icon: AppIcon,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    value: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    PressedOverlay(colors.onBackground) {
        Row(
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = ComponentDimens.listRowMinHeight)
                .padding(horizontal = Spacing.space4, vertical = Spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon.res), null, Modifier.size(ComponentDimens.iconList), tint = colors.onBackground)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.untrimmed(), color = colors.onBackground)
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodySmall.untrimmed(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (value != null) {
                Text(value, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            } else {
                Icon(
                    painterResource(AppIcon.ChevronRight.res),
                    null,
                    Modifier.size(ComponentDimens.iconList),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}
