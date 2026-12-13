// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.publicshare.readlark.ui.theme.AppTheme

/**
 * DESIGN_SYSTEM.md › App mark: the 56 dp coral tile with 18 dp corners and the waveform in
 * `on-coral` (ST4, and the system surfaces SY1, SY2, SY4). Decorative: the name beside it says it.
 */
@Composable
fun AppMark(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(ComponentDimens.appMark)
            .background(AppTheme.extended.coral, RoundedCornerShape(ComponentDimens.appMarkRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(AppIcon.GraphicEq.res),
            contentDescription = null,
            tint = AppTheme.extended.onCoral,
            modifier = Modifier.size(ComponentDimens.appMarkIcon),
        )
    }
}
