// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Voice card (VO1, F05): one choice in the "Reading voice" radio group. A 24 dp
 * radio, the [name] in `title`, the muted [details] line ("Studio-quality voice · 351 MB · installed"),
 * then [content] (capability tags, a Download button or the reason it cannot run). `paper-raised`
 * on a 1 dp `rule` ring, `radius-card`; the selected card has a 2 dp `primary` ring, so the choice
 * is a change of shape as well as colour. A card that cannot be chosen yet is not selectable;
 * [unsupported] also mutes the name and radio (VO1-unsupported).
 */
@Composable
fun VoiceCard(
    name: String,
    details: String,
    selected: Boolean,
    selectable: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    unsupported: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected, enabled = selectable, role = Role.RadioButton, onClick = onSelect),
        shape = shape,
        color = colors.surfaceContainer,
        border = if (selected) {
            BorderStroke(ComponentDimens.radioRing, colors.primary)
        } else {
            BorderStroke(ComponentDimens.hairline, colors.outlineVariant)
        },
    ) {
        Row(Modifier.padding(Spacing.space4), horizontalArrangement = Arrangement.spacedBy(ComponentDimens.rowGap)) {
            VoiceRadio(selected, Modifier.padding(top = Spacing.space1 / 2).alpha(if (unsupported) DIM else 1f))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (unsupported) colors.onSurfaceVariant else colors.onBackground,
                )
                Text(details, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                content()
            }
        }
    }
}

/** The radio: a 2 dp ring, `outline` when off; `primary` ring and 12 dp dot when on. */
@Composable
private fun VoiceRadio(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(ComponentDimens.radioSize)
            .border(ComponentDimens.radioRing, if (selected) colors.primary else colors.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(ComponentDimens.radioDot).background(colors.primary, CircleShape))
    }
}

/**
 * A voice card's reason line: a 16 dp icon and the words, 6 dp apart. Info (E-DL-05): `info` icon,
 * `ink` words. [danger] (E-DL-01, E-DL-04): `danger` icon and words. [icon] replaces the default
 * (VO2's `wifi`); [muted] sets icon and words in `ink-muted` (VO2's "On Wi-Fi" note).
 */
@Composable
fun VoiceReason(
    text: String,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    icon: AppIcon? = null,
    muted: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val words = when {
        danger -> colors.error
        muted -> colors.onSurfaceVariant
        else -> colors.onBackground
    }
    val tint = if (danger || muted) words else AppTheme.extended.info
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ComponentDimens.inlineIconGap)) {
        Icon(
            painterResource((icon ?: if (danger) AppIcon.Error else AppIcon.Info).res),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.padding(top = Spacing.space1 / 2).size(ComponentDimens.inlineIcon),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = words)
    }
}

private const val DIM = ComponentDimens.UNSUPPORTED_RADIO_ALPHA
