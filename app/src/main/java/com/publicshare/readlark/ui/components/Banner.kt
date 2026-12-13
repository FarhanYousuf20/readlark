// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Banner: inline, non-modal, for things that stay true while the user is on the
 * screen. `paper-sunken`, `radius-card`, an icon in `info`, `warning` or `success`, caption text in `ink`, an
 * optional single text action on the right. Never dismissed automatically.
 */
@Composable
fun Banner(
    message: AnnotatedString,
    kind: BannerKind,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    raised: Boolean = false,
) {
    val (icon, tint) = when (kind) {
        BannerKind.Info -> AppIcon.Info to AppTheme.extended.info
        BannerKind.Warning -> AppIcon.Error to AppTheme.extended.warning
        BannerKind.Success -> AppIcon.Check to AppTheme.extended.success
    }
    // At large font scales the action moves under the text, so the message keeps its width.
    val stacked = actionLabel != null && LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bannerGround(raised)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
        verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon.res),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(ComponentDimens.iconList),
        )
        val text = @Composable {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
        }
        if (stacked) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Box(Modifier.fillMaxWidth()) { text() }
                TextLinkButton(actionLabel.orEmpty(), onAction)
            }
        } else {
            Box(Modifier.weight(1f)) { text() }
            if (actionLabel != null) TextLinkButton(actionLabel, onAction)
        }
    }
}

private const val STACK_FONT_SCALE = 1.3f

/** `paper-sunken`, or [raised]: `paper-raised` with a 1 dp `rule` ring (the ON1 Ready hint over the page). */
@Composable
private fun Modifier.bannerGround(raised: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    return if (raised) {
        background(colors.surfaceContainer, shape).border(ComponentDimens.hairline, colors.outlineVariant, shape)
    } else {
        background(colors.surfaceVariant, shape)
    }
}

/**
 * DESIGN_SYSTEM.md › Banner, with a capability [StatusTag] in place of the icon (PL3: "Live",
 * "Ahead"), the tag and the caption read together.
 */
@Composable
fun TagBanner(kind: StatusTagKind, tag: String, message: AnnotatedString, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        StatusTag(kind, tag)
        Text(
            message,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/**
 * DESIGN_SYSTEM.md › Banner, as an offer (PL6): the `schedule` icon in `warning`, the [message] in
 * bold, then a primary [accept] and a quiet [dismiss] under it. It appears without being asked
 * for, so TalkBack announces it politely. Nothing happens until a tap (F04: never an automatic switch).
 */
@Composable
fun OfferBanner(
    message: String,
    accept: String,
    onAccept: () -> Unit,
    dismiss: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        Icon(
            painterResource(AppIcon.Schedule.res),
            contentDescription = null,
            tint = AppTheme.extended.warning,
            modifier = Modifier.size(ComponentDimens.iconList),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.space2)) {
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
                verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                PrimaryButton(accept, onAccept)
                TextLinkButton(dismiss, onDismiss)
            }
        }
    }
}

/** [Banner] with plain words. */
@Composable
fun Banner(
    message: String,
    kind: BannerKind,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) = Banner(AnnotatedString(message), kind, modifier, actionLabel, onAction)
