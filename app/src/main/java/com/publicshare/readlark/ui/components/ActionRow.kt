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
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Action row (LB4, ar.css `.li`): a 24 dp icon and a `body` label, 16 dp apart,
 * at least 56 dp tall, 16 dp side padding; the whole row is the button. [danger] colours the icon
 * and label `danger` (Remove from library), words carrying the meaning as well as the colour.
 */
@Composable
fun ActionRow(
    icon: AppIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (danger) colors.error else colors.onBackground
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
            Icon(painterResource(icon.res), null, Modifier.size(ComponentDimens.iconList), tint = tint)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = tint)
        }
    }
}

/**
 * DESIGN_SYSTEM.md › Detail row (LB4 Details): a muted `caption` label over its `body` value,
 * 8 dp top and bottom. Read as one item ("Pages, 312").
 */
@Composable
fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(vertical = Spacing.space2).semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground)
    }
}
