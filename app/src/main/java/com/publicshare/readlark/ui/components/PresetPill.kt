// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Preset pills (PL3 quick speeds, PL4 sleep timer): a 48 dp tall, fully round
 * pill with a 1 dp `outline` ring and `label` text. A choice ([selected] not null) fills with
 * `primary` when selected and is read as selected; an action ([selected] null, such as "+ 5 min")
 * is a plain button. Speed pills use the 56 dp minimum width so five fit one row; timer pills 64 dp.
 */
@Composable
fun PresetPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    minWidth: Dp = ComponentDimens.presetMinWidth,
    contentDescription: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val on = selected == true
    val source = remember { MutableInteractionSource() }
    val click = if (selected == null) {
        Modifier.clickable(source, ripple(), role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(on, source, ripple(), role = Role.RadioButton, onClick = onClick)
    }
    PressedOverlay(if (on) colors.onPrimary else colors.onBackground) {
        Surface(
            modifier = modifier.focusRing(source, ComponentDimens.presetHeight / 2),
            shape = CircleShape,
            color = if (on) colors.primary else Color.Transparent,
            contentColor = if (on) colors.onPrimary else colors.onBackground,
            border = if (on) null else BorderStroke(ComponentDimens.hairline, colors.outline),
        ) {
            Box(
                modifier = Modifier
                    .then(click)
                    .then(contentDescription?.let { Modifier.semantics { this.contentDescription = it } } ?: Modifier)
                    .heightIn(min = ComponentDimens.presetHeight)
                    .widthIn(min = minWidth)
                    .padding(horizontal = ComponentDimens.presetPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

/** A wrapping row of [PresetPill]s, 8 dp apart, read by TalkBack as one group named [groupLabel]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetRow(groupLabel: String, modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = modifier
            .semantics { contentDescription = groupLabel }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
        content = content,
    )
}
