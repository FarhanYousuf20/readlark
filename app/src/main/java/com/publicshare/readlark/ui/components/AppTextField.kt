// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * DESIGN_SYSTEM.md › Text field (LB3, ar.css `.field`): `radius-md`, a 1.5 dp `outline` ring that
 * turns 2 dp `primary` when focused and 2 dp `warning` when [isError]; the [label] in `caption`
 * inside the top of the field (muted, `primary` when focused), then the text in `body`.
 * [placeholder] shows while empty; TalkBack reads the label and the placeholder as the field's
 * name. [expand] makes the field fill the height it is given (the paste box).
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = false,
    isError: Boolean = false,
    expand: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val warning = AppTheme.extended.warning
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ring = when {
        isError -> warning
        focused -> colors.primary
        else -> colors.outline
    }
    val labelColor = when {
        isError -> warning
        focused -> colors.primary
        else -> colors.onSurfaceVariant
    }
    val width = if (isError || focused) ComponentDimens.focusRing else ComponentDimens.outlineRing
    val shape = MaterialTheme.shapes.medium
    // The ring sits in a 2 dp frame around the field, outside its bounds, so the field's own area
    // holds only its words (the contrast check reads the ring as text otherwise).
    val inset = ComponentDimens.focusRing
    Box(
        modifier
            .fillMaxWidth()
            .border(width, ring, shape)
            .padding(inset),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = if (expand) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onBackground),
            singleLine = singleLine,
            cursorBrush = SolidColor(colors.primary),
            interactionSource = source,
            decorationBox = { inner ->
                Column(
                    Modifier
                        .then(if (expand) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                        .padding(horizontal = Spacing.space4 - inset, vertical = Spacing.space3 - inset),
                ) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = labelColor)
                    Box(Modifier.padding(top = Spacing.space1)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                }
            },
        )
    }
}
