// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Loading (SH1): a book row's shape in `paper-sunken` blocks, a 48 x 60 cover
 * and two bars (70% and 45% wide), with the row's own size and padding so nothing jumps when the
 * books arrive. [raised] gives it the current book's ground. Static: no shimmer (owner, 4 Dec 2026).
 * Decorative; the list that holds the rows carries the spoken label.
 */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier, raised: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val block = colors.surfaceVariant
    val bar = RoundedCornerShape(Dimens.tagRadius)
    val ground = if (raised) {
        Modifier.raisedGround(colors.outlineVariant, colors.surfaceContainer, shape.radius())
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(ground)
            .heightIn(min = ComponentDimens.rowMinHeight)
            .padding(Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.rowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(ComponentDimens.coverWidth, ComponentDimens.coverHeight)
                .background(block, MaterialTheme.shapes.small),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
            Box(Modifier.fillMaxWidth(TITLE_WIDTH).height(ComponentDimens.skeletonTitle).background(block, bar))
            Box(Modifier.fillMaxWidth(META_WIDTH).height(ComponentDimens.skeletonMeta).background(block, bar))
        }
    }
}

private const val TITLE_WIDTH = 0.7f // SH1 .skel width 70%
private const val META_WIDTH = 0.45f // SH1 .skel width 45%
