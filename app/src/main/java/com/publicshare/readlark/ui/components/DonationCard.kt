// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Donation card (SH5, F10): shown once, at the top of the Library. A coral heart
 * on a `deep` tile, the title and a muted caption, a close button, then "Support the project"
 * (outline) and "No thanks" (text). Every way out hides it for good; the caller records that.
 * No badge, no colour alarm: it is an offer, not a warning.
 */
@Composable
fun DonationCard(onSupport: () -> Unit, onNoThanks: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.donation_label)
    Surface(
        modifier = modifier.fillMaxWidth().semantics { paneTitle = label },
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(ComponentDimens.hairline, colors.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.space4)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space3)) {
                Box(
                    Modifier
                        .size(ComponentDimens.donationTile)
                        .background(AppTheme.extended.deep, MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(AppIcon.Favorite.res), null, tint = AppTheme.extended.coral)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.donation_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                    )
                    Text(
                        stringResource(R.string.donation_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.space1),
                    )
                }
                // ar.css: margin -8px -8px 0 0, so the 24 dp glyph lines up with the card's padding.
                TopBarIconButton(
                    AppIcon.Close,
                    stringResource(R.string.donation_dismiss),
                    onNoThanks,
                    Modifier.offset(x = Spacing.space2, y = -Spacing.space2),
                )
            }
            Row(
                Modifier.padding(top = Spacing.space3),
                horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlineButton(stringResource(R.string.action_support), onSupport)
                TextLinkButton(stringResource(R.string.action_no_thanks), onNoThanks)
            }
        }
    }
}
