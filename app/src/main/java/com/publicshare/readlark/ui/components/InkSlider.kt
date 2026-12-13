// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.publicshare.readlark.R
import kotlin.math.roundToInt

/**
 * The sheets' slider (ar.css `.slider`): a 48 dp tall row, a 4 dp `rule` track with an `ink` fill
 * and a 24 dp `ink` thumb, stepping [steps] times across [range]. An optional 2 x 32 dp [marker]
 * (the speed sheet's live limit). TalkBack reads [label] and [spoken].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InkSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    label: String,
    spoken: String,
    modifier: Modifier = Modifier,
    marker: Float? = null,
    markerColor: Color = Color.Unspecified,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val rule = MaterialTheme.colorScheme.outlineVariant
    val span = range.endInclusive - range.start
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = range,
        steps = steps,
        modifier = modifier
            .fillMaxWidth()
            .height(ComponentDimens.sliderHeight)
            .semantics {
                contentDescription = label
                stateDescription = spoken
            },
        thumb = { Box(Modifier.size(ComponentDimens.sliderThumb).background(ink, CircleShape)) },
        track = { state ->
            Canvas(Modifier.fillMaxWidth().height(ComponentDimens.liveMarkerHeight)) {
                val h = ComponentDimens.progressBar.toPx()
                val y = (size.height - h) / 2
                val r = CornerRadius(h / 2)
                val f = (state.value - range.start) / span
                drawRoundRect(rule, Offset(0f, y), Size(size.width, h), r)
                drawRoundRect(ink, Offset(0f, y), Size(size.width * f, h), r)
                if (marker != null) {
                    val x = size.width * (marker - range.start) / span
                    val w = ComponentDimens.liveMarkerWidth.toPx()
                    drawRect(markerColor, Offset(x - w / 2, 0f), Size(w, size.height))
                }
            }
        },
    )
}

/** The labels under a sheet slider, spread across its width, muted `caption`; hidden from TalkBack. */
@Composable
internal fun SliderTicks(ticks: List<String>) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        ticks.forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * DESIGN_SYSTEM.md › Text size slider (RD2): [size] in sp from [TEXT_SIZE_MIN] to [TEXT_SIZE_MAX]
 * in [TEXT_SIZE_STEP] steps (F07), on the sheets' slider, with the 14, 18, 24 and 32 labels.
 */
@Composable
fun TextSizeSlider(size: Int, onSizeChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        InkSlider(
            value = size.toFloat(),
            onValueChange = { raw ->
                val v = TEXT_SIZE_MIN + ((raw - TEXT_SIZE_MIN) / TEXT_SIZE_STEP).roundToInt() * TEXT_SIZE_STEP
                if (v != size) onSizeChange(v)
            },
            range = TEXT_SIZE_MIN.toFloat()..TEXT_SIZE_MAX.toFloat(),
            steps = (TEXT_SIZE_MAX - TEXT_SIZE_MIN) / TEXT_SIZE_STEP - 1,
            label = stringResource(R.string.text_size_title),
            spoken = stringResource(R.string.text_size_value, size),
        )
        SliderTicks(stringArrayResource(R.array.text_size_ticks).toList())
    }
}

/** F07 text view font: 14 to 32 sp in 2 sp steps, default 18 sp, one setting for the whole app. */
const val TEXT_SIZE_MIN = 14
const val TEXT_SIZE_MAX = 32
const val TEXT_SIZE_STEP = 2
const val TEXT_SIZE_DEFAULT = 18
