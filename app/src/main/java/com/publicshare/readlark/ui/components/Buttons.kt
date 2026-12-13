// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Buttons: 48 dp tall, `radius-lg` corners, `label` text, a verb first.
 * One [PrimaryButton] per screen or sheet; [OutlineButton] for the second choice; [TextLinkButton]
 * for a third or quiet action; [DangerButton] only to confirm a destructive action (LB5).
 * Disabled buttons stay focusable and announced (Material keeps them in the semantics tree).
 */
@Composable
fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    busy: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    FilledButton(label, onClick, modifier, enabled && !busy, icon, filledColors(c.primary, c.onPrimary), busy)
}

@Composable
fun DangerButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
    busy: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    FilledButton(label, onClick, modifier, enabled && !busy, icon, filledColors(c.error, c.onError), busy)
}

@Composable
fun OutlineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: AppIcon? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val disabled = AppTheme.extended.inkDisabled
    val source = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.medium
    PressedOverlay(ink) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = ComponentDimens.buttonHeight).focusRing(source, shape.radius()),
            enabled = enabled,
            shape = shape,
            border = BorderStroke(
                ComponentDimens.outlineRing,
                if (enabled) MaterialTheme.colorScheme.outline else disabled,
            ),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ink, disabledContentColor = disabled),
            contentPadding = PaddingValues(horizontal = Spacing.space6),
            interactionSource = source,
        ) { Content(label, icon) }
    }
}

@Composable
fun TextLinkButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.onBackground,
) {
    val ink = color // `ink`; `paper` on the snackbar's `ink` ground
    val source = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.medium
    PressedOverlay(ink) {
        TextButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = ComponentDimens.buttonHeight).focusRing(source, shape.radius()),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.textButtonColors(
                contentColor = ink,
                disabledContentColor = AppTheme.extended.inkDisabled,
            ),
            contentPadding = PaddingValues(horizontal = ComponentDimens.buttonPaddingText),
            interactionSource = source,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, textDecoration = TextDecoration.Underline)
        }
    }
}

/**
 * DESIGN_SYSTEM.md › Add PDF button (LB1): the one floating button, `primary` with a 20 dp icon and
 * label, 56 dp tall, `radius-md`, 20 dp side padding, and the only shadow besides sheets
 * (`shadow-fab`). The caller places it 16 dp from the end edge, above the mini player.
 */
@Composable
fun ExtendedFab(label: String, icon: AppIcon, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val dark = isDarkGround()
    val source = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.medium
    val shadow = Shadow(
        radius = ComponentDimens.fabShadowBlur,
        color = if (dark) c.scrim.copy(alpha = 1f) else c.onBackground,
        offset = DpOffset(0.dp, Spacing.space1),
        alpha = if (dark) ComponentDimens.FAB_SHADOW_ALPHA_DARK else ComponentDimens.FAB_SHADOW_ALPHA,
    )
    PressedOverlay(c.onBackground) {
        Button(
            onClick = onClick,
            modifier = modifier
                .heightIn(min = ComponentDimens.fabHeight)
                .dropShadow(shape, shadow)
                .focusRing(source, shape.radius()),
            shape = shape,
            colors = filledColors(c.primary, c.onPrimary),
            contentPadding = PaddingValues(horizontal = ComponentDimens.fabPadding),
            interactionSource = source,
        ) { Content(label, icon) }
    }
}

@Composable
private fun FilledButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: AppIcon?,
    colors: ButtonColors,
    busy: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val shape = MaterialTheme.shapes.medium
    PressedOverlay(MaterialTheme.colorScheme.onBackground) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = ComponentDimens.buttonHeight).focusRing(source, shape.radius()),
            enabled = enabled,
            shape = shape,
            colors = colors,
            contentPadding = PaddingValues(horizontal = Spacing.space6),
            interactionSource = source,
        ) { Content(label, icon, busy) }
    }
}

/** Disabled: `ink-disabled` fill with `ink` text (readable in both themes), no ring. */
@Composable
private fun filledColors(container: Color, content: Color): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = container,
    contentColor = content,
    disabledContainerColor = AppTheme.extended.inkDisabled,
    disabledContentColor = MaterialTheme.colorScheme.onBackground,
)

/**
 * The label with its optional icon. [busy] (LB3 "Save button shows progress") puts a still-turning
 * 20 dp ring where the icon goes; the button is disabled meanwhile and says the same words.
 */
@Composable
private fun RowScope.Content(label: String, icon: AppIcon?, busy: Boolean = false) {
    if (busy) {
        CircularProgressIndicator(
            Modifier.size(ComponentDimens.iconButton),
            color = LocalContentColor.current,
            strokeWidth = ComponentDimens.outlineRing,
        )
        Spacer(Modifier.size(Spacing.space2))
    } else if (icon != null) {
        Icon(painterResource(icon.res), contentDescription = null, modifier = Modifier.size(ComponentDimens.iconButton))
        Spacer(Modifier.size(Spacing.space2))
    }
    Text(label, style = MaterialTheme.typography.labelLarge)
}
