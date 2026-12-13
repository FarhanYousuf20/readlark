// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppBottomSheet
import com.publicshare.readlark.ui.components.PresetPill
import com.publicshare.readlark.ui.components.SheetAction
import com.publicshare.readlark.ui.components.SpeedSlider
import com.publicshare.readlark.ui.components.StatusTagKind
import com.publicshare.readlark.ui.components.TagBanner
import com.publicshare.readlark.ui.theme.Spacing
import kotlin.math.abs

/**
 * PL3: the [speed]; the voice's [liveLimit] on this phone (null for the phone's voice, which shows
 * no limit, I8); the [voice] name; the expected first wait D in seconds above the limit
 * ([waitSeconds], from F04's formula); and [maxSpeed], where the slider stops when faster is
 * unavailable for this voice, with the [fasterVoice] to suggest.
 */
/** Tag of the speed sheet's caption: the e2e tests' sign that this sheet is open. */
const val SPEED_SHEET_TAG = "sheet-speed"

@Immutable
data class SpeedSheetState(
    val speed: Float,
    val liveLimit: Float?,
    val voice: String,
    val waitSeconds: Int? = null,
    val maxSpeed: Float = SPEED_MAX,
    val fasterVoice: String? = null,
)

/**
 * PL3 events: a new speed (heard within 0.5 s), "Use for all books", and Done. From Settings the
 * speed already is the default, so [onUseForAll] is null and the button is not shown (owner, 5 Dec 2026).
 */
@Immutable
data class SpeedSheetEvents(
    val onSpeed: (Float) -> Unit,
    val onUseForAll: (() -> Unit)?,
    val onDone: () -> Unit,
)

/** Where [SpeedSheetState.speed] sits for this voice (F04 tiers). */
enum class SpeedTier { Live, Ahead, Unavailable }

fun SpeedSheetState.tier(): SpeedTier = when {
    liveLimit == null || speed <= liveLimit + EPSILON -> SpeedTier.Live
    maxSpeed < SPEED_MAX && speed >= maxSpeed - EPSILON -> SpeedTier.Unavailable
    else -> SpeedTier.Ahead
}

/**
 * F04 expected wait as shown: rounded up to 5 s below a minute, to whole minutes above. Null when
 * it is 2 s or less, which is not worth a word (PL3-ahead).
 */
fun shownWaitSeconds(seconds: Int?): Int? = when {
    seconds == null || seconds <= WAIT_SHOWN_ABOVE -> null
    seconds < SECONDS_PER_MINUTE -> (seconds + WAIT_STEP - 1) / WAIT_STEP * WAIT_STEP
    else -> (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE * SECONDS_PER_MINUTE
}

/**
 * PL3 Speed (F04): the speed in `display` beside the heading; the slider with the live-limit
 * marker; a banner with the Live, Ahead or Unavailable tag and F04's caption; the five presets;
 * then "Use for all books" and Done. Nothing is ever blocked below [SpeedSheetState.maxSpeed].
 */
@Composable
fun SpeedSheet(state: SpeedSheetState, events: SpeedSheetEvents) {
    AppBottomSheet(
        stringResource(R.string.speed_slider_label),
        stringResource(R.string.action_done),
        events.onDone,
        trailing = { SpeedValue(state.speed) },
        secondary = events.onUseForAll?.let { SheetAction(stringResource(R.string.action_use_for_all_books), it) },
        closeIsPrimary = true,
    ) {
        SpeedContent(state, events.onSpeed)
    }
}

/** "1.2x" at the heading's end; TalkBack hears it from the slider. */
@Composable
fun RowScope.SpeedValue(speed: Float) {
    Text(
        stringResource(R.string.speed_value, speed),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.alignByBaseline().clearAndSetSemantics {},
    )
}

/** The sheet's body: slider, caption banner and presets. */
@Composable
fun ColumnScope.SpeedContent(state: SpeedSheetState, onSpeed: (Float) -> Unit) {
    SpeedSlider(state.speed, onSpeed, state.liveLimit, maxSpeed = state.maxSpeed)
    TagBanner(
        kind = when (state.tier()) {
            SpeedTier.Live -> StatusTagKind.Live
            SpeedTier.Ahead -> StatusTagKind.Ahead
            SpeedTier.Unavailable -> StatusTagKind.Unavailable
        },
        tag = stringResource(
            when (state.tier()) {
                SpeedTier.Live -> R.string.tag_live
                SpeedTier.Ahead -> R.string.tag_ahead
                SpeedTier.Unavailable -> R.string.tag_unavailable
            },
        ),
        message = speedCaption(state),
        // The e2e tests find which sheet is open by this tag (a sheet is its own window).
        modifier = Modifier
            .padding(top = Spacing.space4)
            .semantics { testTagsAsResourceId = true }
            .testTag(SPEED_SHEET_TAG),
    )
    val group = stringResource(R.string.speed_presets_group)
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Spacing.space4).semantics { contentDescription = group },
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        SPEED_PRESETS.forEach { preset ->
            PresetPill(
                stringResource(R.string.speed_preset, preset),
                { onSpeed(preset) },
                selected = abs(state.speed - preset) < EPSILON,
                contentDescription = stringResource(R.string.speed_value_plain, preset),
            )
        }
    }
}

/** F04's caption for the tier, the speed or limit in bold. */
@Composable
private fun speedCaption(state: SpeedSheetState): AnnotatedString {
    val limit = state.liveLimit?.let { stringResource(R.string.speed_value, it) }
    val speed = stringResource(R.string.speed_value, state.speed)
    return when (state.tier()) {
        SpeedTier.Live -> if (limit == null) {
            AnnotatedString(stringResource(R.string.speed_caption_phone))
        } else {
            bold(stringResource(R.string.speed_caption_live, state.voice, limit), limit)
        }
        SpeedTier.Ahead -> {
            val wait = shownWaitSeconds(state.waitSeconds)
            val text = if (wait == null) {
                stringResource(R.string.speed_caption_ahead_short, speed)
            } else {
                stringResource(R.string.speed_caption_ahead, speed, waitWords(wait))
            }
            bold(text, speed)
        }
        SpeedTier.Unavailable -> {
            val tooFast = stringResource(R.string.speed_value, state.maxSpeed + SPEED_STEP)
            val faster = state.fasterVoice
            val text = if (faster == null) {
                stringResource(R.string.speed_caption_unavailable_alone, tooFast) // no faster voice to suggest
            } else {
                stringResource(R.string.speed_caption_unavailable, tooFast, faster)
            }
            bold(text, tooFast)
        }
    }
}

@Composable
private fun waitWords(seconds: Int): String = if (seconds < SECONDS_PER_MINUTE) {
    pluralStringResource(R.plurals.wait_seconds, seconds, seconds)
} else {
    val minutes = seconds / SECONDS_PER_MINUTE
    pluralStringResource(R.plurals.wait_minutes, minutes, minutes)
}

private fun bold(text: String, part: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val at = text.indexOf(part)
    if (at >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), at, at + part.length)
}

/** F04 presets and range. */
val SPEED_PRESETS = listOf(0.8f, 1.0f, 1.2f, 1.4f, 1.8f)
const val SPEED_MAX = 3.0f
private const val SPEED_STEP = 0.1f
private const val EPSILON = 0.001f
private const val WAIT_SHOWN_ABOVE = 2
private const val WAIT_STEP = 5
private const val SECONDS_PER_MINUTE = 60
