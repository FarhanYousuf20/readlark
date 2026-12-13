// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import kotlin.math.roundToInt

/**
 * DESIGN_SYSTEM.md › Speed slider: 0.5x to 3.0x in 0.1 steps. `rule` track, `ink` fill and thumb,
 * and a 2 x 32 dp `success` marker at [liveLimit] (the voice's live limit on this phone; null for
 * the system voice, which has no limit). Nothing blocks a speed above the limit. A haptic tick at
 * 1.0x; TalkBack moves it 0.1 per swipe and reads "1.2 times, live" or "… prepares ahead".
 */
@Composable
fun SpeedSlider(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    liveLimit: Float?,
    modifier: Modifier = Modifier,
    maxSpeed: Float = MAX_SPEED,
) {
    val success = AppTheme.extended.success
    val haptics = LocalHapticFeedback.current
    var last by remember { mutableFloatStateOf(speed) }
    LaunchedEffect(speed) { last = speed } // a preset pill moved it: the 1.0x tick counts from there (UI-07)
    val spoken = when {
        liveLimit == null -> stringResource(R.string.speed_value_plain, speed)
        speed <= liveLimit + EPSILON -> stringResource(R.string.speed_value_live, speed)
        else -> stringResource(R.string.speed_value_ahead, speed)
    }
    val label = stringResource(R.string.speed_slider_label)
    Column(modifier.fillMaxWidth()) {
        InkSlider(
            value = speed,
            onValueChange = { raw ->
                // Above [maxSpeed] the voice cannot keep up even ahead: the slider stops there (F04).
                val v = minOf((raw * STEPS_PER_UNIT).roundToInt() / STEPS_PER_UNIT, maxSpeed)
                // A tick when the value reaches or crosses 1.0x.
                if ((last - 1f) * (v - 1f) <= 0f && v != last) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
                last = v
                onSpeedChange(v)
            },
            range = MIN_SPEED..MAX_SPEED,
            steps = STEPS,
            label = label,
            spoken = spoken,
            marker = liveLimit,
            markerColor = success,
        )
        SliderTicks(stringArrayResource(R.array.speed_ticks).toList())
    }
}

private const val MIN_SPEED = 0.5f
private const val MAX_SPEED = 3.0f
private const val STEPS_PER_UNIT = 10f
private const val STEPS = 24 // 26 values from 0.5 to 3.0, minus the two ends
private const val EPSILON = 0.001f

