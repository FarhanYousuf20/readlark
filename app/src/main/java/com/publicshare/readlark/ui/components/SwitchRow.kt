// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed

/**
 * A settings row with a switch (ST1). The whole row toggles: one touch target and one TalkBack item
 * ("Hide title on lock screen, Shows …, switch, off"); the switch itself is drawing only.
 * Off: 2 dp `outline` ring and a small `outline` thumb; on: `primary` track, `on-primary` thumb.
 */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    supporting: String? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = Spacing.space4,
) {
    val colors = MaterialTheme.colorScheme
    PressedOverlay(colors.onBackground) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = ComponentDimens.listRowMinHeight)
                .padding(horizontal = horizontalPadding, vertical = Spacing.space2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    painterResource(icon.res),
                    null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(ComponentDimens.iconList),
                )
            }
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
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = colors.primary,
                    checkedThumbColor = colors.onPrimary,
                    uncheckedTrackColor = colors.background,
                    uncheckedBorderColor = colors.outline,
                    uncheckedThumbColor = colors.outline,
                ),
            )
        }
    }
}
