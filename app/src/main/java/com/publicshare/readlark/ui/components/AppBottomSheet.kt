// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * DESIGN_SYSTEM.md › Bottom sheet: modal, for speed, sleep timer, chapters, voice picker and book
 * actions. Opens at content height (at most 90% of the window, then the content scrolls). Back,
 * swipe down, a tap on the scrim or the [closeLabel] button ("Close", "Done": the tap alternative
 * to dragging, ACCESSIBILITY.md 2.5.7) closes it and then calls [onDismiss].
 *
 * Focus moves to the title on open; [returnFocusTo] (the chip that opened it) gets it back on close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    title: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    returnFocusTo: FocusRequester? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    secondary: SheetAction? = null,
    closeIsPrimary: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val dismiss = {
        onDismiss()
        returnFocusTo?.requestFocus()
        Unit
    }
    ModalBottomSheet(
        onDismissRequest = dismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = Color.Transparent,
        scrimColor = MaterialTheme.colorScheme.scrim,
        tonalElevation = 0.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        val close: () -> Unit = {
            scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) dismiss() }
        }
        SheetSurface(
            title,
            closeLabel,
            close,
            supporting = supporting,
            requestTitleFocus = true,
            leading = leading,
            trailing = trailing,
            secondary = secondary,
            closeIsPrimary = closeIsPrimary,
            content = content,
        )
    }
}

/** A sheet's second button, a text link on the left of the close button ("Reset to 18"). */
@Immutable
data class SheetAction(val label: String, val onClick: () -> Unit)

/**
 * The sheet as drawn, without its window: handle, heading, optional caption, content, close button.
 * [leading] goes before the heading and caption, centred beside them (LB4: the book's cover).
 * [trailing] sits at the heading's end on its baseline (RD2, PL3: the current value; give it
 * `Modifier.alignByBaseline()`). [secondary] adds a text link on the left of the close button,
 * and [closeIsPrimary] draws the close button as the primary button ("Done").
 */
@Composable
fun SheetSurface(
    title: String,
    closeLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    requestTitleFocus: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    secondary: SheetAction? = null,
    closeIsPrimary: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = isDarkGround()
    val rule = colors.outlineVariant
    val titleFocus = remember { FocusRequester() }
    val maxHeight = with(LocalDensity.current) {
        (LocalWindowInfo.current.containerSize.height * MAX_HEIGHT_FRACTION).toDp()
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sheetGround(dark, rule, colors.onBackground)
            .background(colors.surfaceContainer, SheetShape)
            .navigationBarsPadding()
            .heightIn(max = maxHeight)
            .semantics { paneTitle = title }
            .padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space2, bottom = Spacing.space4),
    ) {
        Box(
            Modifier
                .padding(top = Spacing.space2, bottom = Spacing.space4)
                .size(Spacing.space8, Spacing.space1)
                .background(colors.outline, CircleShape)
                .align(Alignment.CenterHorizontally),
        )
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ComponentDimens.rowGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .alignByBaseline()
                                .semantics { heading() }
                                .focusRequester(titleFocus)
                                .focusable(),
                        )
                        trailing?.invoke(this)
                    }
                    if (supporting != null) {
                        Spacer(Modifier.height(Spacing.space1))
                        Text(supporting, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(if (leading != null) Spacing.space3 else Spacing.space4))
            content()
        }
        SheetFooter(closeLabel, onClose, secondary, closeIsPrimary)
    }
    if (requestTitleFocus) LaunchedEffect(Unit) { titleFocus.requestFocus() }
}

/**
 * The sheet's buttons: [secondary] on the left, the close button on the right. At font scale 130%
 * and above, with two buttons, they stack at the right, so neither is squeezed.
 */
@Composable
private fun SheetFooter(closeLabel: String, onClose: () -> Unit, secondary: SheetAction?, closeIsPrimary: Boolean) {
    val close = @Composable {
        if (closeIsPrimary) PrimaryButton(closeLabel, onClose) else TextLinkButton(closeLabel, onClose)
    }
    if (secondary != null && LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(
            Modifier.fillMaxWidth().padding(top = Spacing.space4 + Spacing.space1),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(Spacing.space2),
        ) {
            TextLinkButton(secondary.label, secondary.onClick)
            close()
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(top = Spacing.space4 + Spacing.space1),
        horizontalArrangement = if (secondary != null) Arrangement.SpaceBetween else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (secondary != null) TextLinkButton(secondary.label, secondary.onClick)
        close()
    }
}

private const val STACK_FONT_SCALE = 1.3f

/** `shadow-sheet` in light (0 -12 32 at 14% of `ink`); a `rule` hairline along the top in dark. */
private fun Modifier.sheetGround(dark: Boolean, rule: Color, ink: Color): Modifier = if (dark) {
    drawBehind { drawLine(rule, Offset(0f, -density), Offset(size.width, -density), density) }
} else {
    dropShadow(
        SheetShape,
        Shadow(
            radius = Spacing.space8,
            color = ink,
            offset = DpOffset(0.dp, -Spacing.space3),
            alpha = ComponentDimens.SHEET_SHADOW_ALPHA,
        ),
    )
}

private val SheetShape = RoundedCornerShape(topStart = Dimens.sheetRadius, topEnd = Dimens.sheetRadius)
private const val MAX_HEIGHT_FRACTION = 0.9f

/**
 * Lets a list inside the sheet run to the sheet's edges (LB4: ar.css `margin: 0 -24px`), so its
 * rows keep their own 16 dp padding.
 */
fun Modifier.sheetBleed(): Modifier = layout { measurable, constraints ->
    val bleed = Spacing.space6.roundToPx()
    val wide = constraints.copy(
        minWidth = constraints.minWidth + 2 * bleed,
        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * bleed else constraints.maxWidth,
    )
    val placeable = measurable.measure(wide)
    // Audit UI-24: a sheet narrower than its bleed never asks for a negative width.
    layout((placeable.width - 2 * bleed).coerceAtLeast(0), placeable.height) { placeable.place(-bleed, 0) }
}
