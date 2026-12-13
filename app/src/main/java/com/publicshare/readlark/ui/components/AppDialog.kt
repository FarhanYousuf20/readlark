// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/**
 * A dialog, only when the user must act (SH3) or before a destructive step (LB5): optional icon in
 * `primary`, a heading, the message (none when the title says it all, PL2), then the buttons on
 * the right. One action ([confirmLabel]), or the action plus [dismissLabel] ("Not now",
 * "Cancel") as a text button. [destructive] makes the action the danger button; [busy] shows its
 * progress and ignores taps (LB5 "removing"). Back or a tap outside calls [onDismissRequest].
 * [content] goes under the message (LB4 Rename's field); [confirmEnabled] false greys the action.
 */
@Composable
fun AppDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    icon: AppIcon? = null,
    dismissLabel: String? = null,
    destructive: Boolean = false,
    busy: Boolean = false,
    confirmEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
        DialogCard(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            onConfirm = onConfirm,
            onDismiss = onDismissRequest,
            modifier = Modifier.padding(horizontal = Spacing.space6),
            icon = icon,
            dismissLabel = dismissLabel,
            destructive = destructive,
            busy = busy,
            confirmEnabled = confirmEnabled,
            content = content,
        )
    }
}

/** The dialog's card, without its window: `paper-raised`, `radius-xl`, 24 dp padding. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogCard(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    dismissLabel: String? = null,
    destructive: Boolean = false,
    busy: Boolean = false,
    confirmEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    val dark = isDarkGround()
    Surface(
        modifier = modifier
            .widthIn(max = Dimens.contentMax)
            .then(
                if (dark) {
                    Modifier
                } else {
                    Modifier.dropShadow(
                        shape,
                        Shadow(
                            radius = ComponentDimens.dialogShadowBlur,
                            color = colors.onBackground,
                            offset = DpOffset(0.dp, Spacing.space3),
                            alpha = ComponentDimens.DIALOG_SHADOW_ALPHA,
                        ),
                    )
                },
            )
            .semantics { paneTitle = title },
        shape = shape,
        color = colors.surfaceContainer,
        contentColor = colors.onBackground,
        border = if (dark) BorderStroke(ComponentDimens.hairline, colors.outlineVariant) else null,
    ) {
        Column(Modifier.padding(Spacing.space6)) {
            if (icon != null) {
                Icon(
                    painterResource(icon.res),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(ComponentDimens.iconList),
                )
                Spacer(Modifier.height(Spacing.space3))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            if (message != null) {
                Spacer(Modifier.height(Spacing.space2))
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (content != null) {
                Spacer(Modifier.height(Spacing.space4))
                content()
            }
            Spacer(Modifier.height(Spacing.space4 + Spacing.space1))
            DialogButtons(confirmLabel, onConfirm, onDismiss, dismissLabel, destructive, busy, confirmEnabled)
        }
    }
}

/** Cancel (a text button) then the action, on the right; they wrap at large text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogButtons(
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String?,
    destructive: Boolean,
    busy: Boolean,
    confirmEnabled: Boolean,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        if (dismissLabel != null) TextLinkButton(dismissLabel, onDismiss)
        if (destructive) {
            DangerButton(confirmLabel, onConfirm, enabled = confirmEnabled, busy = busy) // as the primary does (UI-24)
        } else {
            PrimaryButton(confirmLabel, onConfirm, enabled = confirmEnabled, busy = busy)
        }
    }
}
