// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import com.publicshare.readlark.ui.theme.AppTheme

/**
 * DESIGN_SYSTEM.md › Chips: a compact 36 dp control that opens a sheet (speed, voice, sleep timer,
 * chapters). Shows the current [value] ("1.2x"; empty for the icon-only Chapters chip);
 * [contentDescription] says both name and value
 * ("Speed 1.2 times. Change speed"). The touch area is padded to 48 dp (Material's minimum
 * interactive size on a clickable Surface). [onDeep] draws it for the player card.
 * Digits are proportional, so the player card's four chips fit one row at 360 dp; [tabularDigits]
 * is for a value that ticks (the sleep timer), so its width stays steady.
 */
@Composable
fun ValueChip(
    value: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    selected: Boolean = false,
    onDeep: Boolean = false,
    tabularDigits: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val onDeepColor = AppTheme.extended.onDeep
    val content = when {
        selected -> colors.onPrimary
        onDeep -> onDeepColor
        else -> colors.onBackground
    }
    val ring = when {
        selected -> colors.primary
        onDeep -> onDeepColor.copy(alpha = ComponentDimens.ON_DEEP_RING_ALPHA)
        else -> colors.outline
    }
    val source = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.small
    PressedOverlay(if (onDeep) onDeepColor else colors.onBackground) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .focusRing(source, shape.radius())
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                    // Only a chip that can be chosen (a preset) has a state to announce.
                    if (selected) this.selected = true
                    // clearAndSetSemantics also drops the Surface's click action: put it back for TalkBack.
                    onClick { onClick(); true }
                },
            shape = shape,
            color = if (selected) colors.primary else Color.Transparent,
            contentColor = content,
            border = BorderStroke(ComponentDimens.hairline, ring),
            interactionSource = source,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = ComponentDimens.chipHeight)
                    .padding(horizontal = if (value.isEmpty()) IconOnlyPadding else ComponentDimens.chipPadding),
                horizontalArrangement = Arrangement.spacedBy(ComponentDimens.chipIconGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(
                        painterResource(icon.res),
                        contentDescription = null,
                        modifier = Modifier.size(ComponentDimens.iconChip),
                    )
                }
                if (value.isNotEmpty()) {
                    val style = MaterialTheme.typography.labelLarge
                    val digits = if (tabularDigits) TNUM else PNUM
                    Text(value, style = style.copy(fontFeatureSettings = digits), maxLines = 1)
                }
            }
        }
    }
}

private const val TNUM = "tnum"
private const val PNUM = "pnum"
private val IconOnlyPadding = ComponentDimens.chipIconOnlyPadding
