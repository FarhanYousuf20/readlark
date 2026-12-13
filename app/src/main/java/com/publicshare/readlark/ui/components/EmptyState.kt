// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › States: an empty state is one line of copy plus the next action, if any (SH2).
 * Without a [title] it is the quiet form: a muted icon and one centred line (Diagnostics, Chapters).
 * With a [title] it is the welcome form of LB1-empty: a coral icon on a `deep` tile, a heading, the
 * line, then [actions] stacked full width.
 */
@Composable
fun EmptyState(
    icon: AppIcon,
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    if (title == null) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.space2),
        ) {
            Icon(
                painterResource(icon.res),
                null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(ComponentDimens.emptyIcon),
            )
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            actions()
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier
                .size(ComponentDimens.emptyTile)
                .background(AppTheme.extended.deep, MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon.res),
                null,
                tint = AppTheme.extended.coral,
                modifier = Modifier.size(ComponentDimens.emptyIcon),
            )
        }
        Spacer(Modifier.height(Spacing.space6))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(Spacing.space2))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.space6))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.space2), content = actions)
    }
}
