// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics

/** One part of a [StorageBar]: its [size] in any unit and its [color]. */
@Immutable
data class StoragePart(val size: Double, val color: Color)

/**
 * DESIGN_SYSTEM.md › Storage bar (ST2): a 10 dp bar on `rule`, one coloured part per kind of file,
 * in proportion. Hidden from TalkBack: the rows under it say the same in words.
 */
@Composable
fun StorageBar(parts: List<StoragePart>, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.size }
    Row(
        modifier
            .fillMaxWidth()
            .height(ComponentDimens.storageBar)
            .clip(RoundedCornerShape(ComponentDimens.storageBar / 2))
            .background(MaterialTheme.colorScheme.outlineVariant)
            .clearAndSetSemantics {},
    ) {
        if (total > 0) {
            parts.filter { it.size > 0 }.forEach {
                Box(Modifier.weight((it.size / total).toFloat()).fillMaxHeight().background(it.color))
            }
        }
    }
}

/** The 10 dp dot that ties a storage row to its part of the bar. Decorative. */
@Composable
fun LegendDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(ComponentDimens.legendDot).background(color, CircleShape))
}
