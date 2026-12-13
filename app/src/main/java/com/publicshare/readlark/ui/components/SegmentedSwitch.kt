// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.Spacing

/**
 * The Reader's view switch (RD1, RD2): a 40 dp pill with a 1 dp `outline` ring and two 48 dp icon
 * segments; the selected one fills with `primary`. Each segment keeps a 48 x 48 dp touch area.
 */
@Composable
fun IconSegmentedSwitch(
    segments: List<IconSegment>,
    selected: Int,
    onSelect: (Int) -> Unit,
    groupLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = groupLabel },
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(ComponentDimens.hairline, colors.outline),
    ) {
        Row(Modifier.height(ComponentDimens.segHeight).selectableGroup()) {
            segments.forEachIndexed { i, segment ->
                val on = i == selected
                Box(
                    modifier = Modifier
                        .width(ComponentDimens.segItemWidth)
                        .height(ComponentDimens.segHeight)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) })
                        .then(if (on) Modifier.background(colors.primary) else Modifier)
                        .semantics { contentDescription = segment.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(segment.icon.res),
                        contentDescription = null,
                        tint = if (on) colors.onPrimary else colors.onBackground,
                        modifier = Modifier.size(ComponentDimens.iconChip),
                    )
                }
            }
        }
    }
}

/**
 * A text segmented control (ST1 Theme: System, Light, Dark): 48 dp tall, `radius-lg`, 1 dp
 * `outline` ring, segments share the width; the selected one fills with `primary`.
 */
@Composable
fun TextSegmentedSwitch(
    segments: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    groupLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = groupLabel },
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        border = BorderStroke(ComponentDimens.hairline, colors.outline),
    ) {
        // At font scale 130% and above the choices stack, full width, so no word breaks (ST1 at 200%).
        if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
            Column(Modifier.selectableGroup()) {
                segments.forEachIndexed { i, label ->
                    TextSegment(label, i == selected, { onSelect(i) }, Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(Modifier.selectableGroup()) {
                segments.forEachIndexed { i, label ->
                    TextSegment(label, i == selected, { onSelect(i) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TextSegment(label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .heightIn(min = ComponentDimens.buttonHeight)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick)
            .then(if (on) Modifier.background(colors.primary) else Modifier)
            .padding(horizontal = Spacing.space2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (on) colors.onPrimary else colors.onBackground,
        )
    }
}

private const val STACK_FONT_SCALE = 1.3f
