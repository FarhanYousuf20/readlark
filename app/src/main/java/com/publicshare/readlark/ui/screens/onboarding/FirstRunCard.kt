// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.components.ProgressBar
import com.publicshare.readlark.ui.components.StatusTag
import com.publicshare.readlark.ui.components.StatusTagKind
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/** What F11 shows under the page in the first session, after 60 s of listening (steps 6 and 7). */
sealed interface FirstRunCard {
    /** ON2: the natural voice's [sizeMb] and its [liveLimit] on this phone, null before a benchmark. */
    @Immutable
    data class Offer(val sizeMb: Int, val liveLimit: Float?) : FirstRunCard

    /** Step 7: the download in real numbers; listening goes on. */
    @Immutable
    data class Downloading(val doneMb: Int, val sizeMb: Int, val wifiOnly: Boolean) : FirstRunCard
}

/** The first-run cards' events. Nothing here switches the voice: only the Switch snackbar does (I7). */
@Immutable
data class FirstRunActions(
    val onDownload: () -> Unit = {},
    val onNotNow: () -> Unit = {},
    val onCancelDownload: () -> Unit = {},
)

/** Shows [card] in the Reader's slot above the player. */
@Composable
fun FirstRunCardView(card: FirstRunCard, actions: FirstRunActions, modifier: Modifier = Modifier) {
    when (card) {
        is FirstRunCard.Offer -> NaturalVoiceOffer(card, actions, modifier)
        is FirstRunCard.Downloading -> DownloadStrip(card, actions.onCancelDownload, modifier)
    }
}

/**
 * ON2 (F11 step 6): inline, never a pop-up. `paper-raised` with a `rule` ring, `radius-card`, 16 dp
 * padding; the title in `title`, the size and offline promise in muted `caption`, the live speed as a
 * Live tag (or "Speed tested after download"), then Download on Wi-Fi beside Not now. It appears
 * without being asked for, so TalkBack announces it politely.
 */
@Composable
private fun NaturalVoiceOffer(offer: FirstRunCard.Offer, actions: FirstRunActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(ComponentDimens.hairline, colors.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.space4)) {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(
                    stringResource(R.string.offer_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.offer_body, offer.sizeMb),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.space1),
                )
                val limit = offer.liveLimit
                if (limit != null) {
                    StatusTag(
                        StatusTagKind.Live,
                        stringResource(R.string.offer_live, stringResource(R.string.speed_value, limit)),
                        Modifier.padding(top = Spacing.space2),
                    )
                } else {
                    Text(
                        stringResource(R.string.offer_untested),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.space2),
                    )
                }
            }
            OfferButtons(actions, Modifier.padding(top = Spacing.space3))
        }
    }
}

/** Download on Wi-Fi fills the row beside Not now; at 130% text and above they stack. */
@Composable
private fun OfferButtons(actions: FirstRunActions, modifier: Modifier) {
    val download = stringResource(R.string.action_download_on_wifi)
    val notNow = stringResource(R.string.action_not_now)
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            PrimaryButton(download, actions.onDownload, Modifier.fillMaxWidth(), icon = AppIcon.Download)
            TextLinkButton(notNow, actions.onNotNow, Modifier.padding(top = Spacing.space2))
        }
    } else {
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryButton(download, actions.onDownload, Modifier.weight(1f), icon = AppIcon.Download)
            TextLinkButton(notNow, actions.onNotNow)
        }
    }
}

/**
 * F11 step 7: a banner (`paper-sunken`, `radius-card`) with the `download` icon in `info`, "Downloading
 * natural voice" in `label`, "41% · 144 of 351 MB · Wi-Fi only" in muted `caption`, the 4 dp bar, and
 * Cancel, always there.
 */
@Composable
private fun DownloadStrip(card: FirstRunCard.Downloading, onCancel: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    // At large text Cancel moves under the words, so the title keeps its width.
    val stacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, MaterialTheme.shapes.large)
            .padding(start = Spacing.space4, end = Spacing.space2, top = Spacing.space3, bottom = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
        verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(AppIcon.Download.res),
            contentDescription = null,
            tint = AppTheme.extended.info,
            modifier = Modifier.size(ComponentDimens.iconList),
        )
        if (stacked) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                DownloadWords(card, Modifier.fillMaxWidth())
                TextLinkButton(stringResource(R.string.action_cancel), onCancel)
            }
        } else {
            DownloadWords(card, Modifier.weight(1f))
            TextLinkButton(stringResource(R.string.action_cancel), onCancel)
        }
    }
}

/** "Downloading natural voice", the numbers, and the 4 dp bar. */
@Composable
private fun DownloadWords(card: FirstRunCard.Downloading, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    // Audit UI-24: never past 100%, whatever the download reports.
    val fraction = if (card.sizeMb > 0) (card.doneMb.toFloat() / card.sizeMb).coerceIn(0f, 1f) else 0f
    val percent = (fraction * PERCENT).toInt()
    Column(modifier) {
        Text(
            stringResource(R.string.first_download_title),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onBackground,
        )
        Text(
            stringResource(
                if (card.wifiOnly) R.string.first_download_detail else R.string.first_download_detail_mobile,
                percent,
                card.doneMb,
                card.sizeMb,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        val label = stringResource(R.string.first_download_description, percent)
        ProgressBar(fraction, label, ComponentDimens.inlineIconGap)
    }
}

private const val STACK_FONT_SCALE = 1.3f
private const val PERCENT = 100
