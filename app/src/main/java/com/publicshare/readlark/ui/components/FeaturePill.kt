// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.publicshare.readlark.ui.theme.PillTextStyle
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Feature pill (ON1 `.pill`): a statement, not a button. 32 dp tall (grows with
 * the text), `paper-sunken`, 10 dp corners, a 16 dp icon 6 dp before the words in 13 sp Bold.
 */
@Composable
fun FeaturePill(icon: AppIcon, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = ComponentDimens.featurePill)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(ComponentDimens.featurePillRadius))
            .padding(horizontal = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.inlineIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon.res),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(ComponentDimens.pillIcon),
        )
        Text(text, style = PillTextStyle, color = MaterialTheme.colorScheme.onBackground)
    }
}
