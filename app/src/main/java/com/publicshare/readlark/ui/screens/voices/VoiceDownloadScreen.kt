// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import com.publicshare.readlark.tts.api.Tiers
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.OutlineButton
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.components.SwitchRow
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.components.VoiceReason
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing
import androidx.compose.ui.unit.dp

/** Where the Natural voice download is (F05 states, VO2). Sizes in MB. */
@Immutable
sealed interface DownloadState {
    /** E-DL-02: no Wi-Fi and mobile data not allowed; resumes by itself when Wi-Fi returns. */
    data object WaitingForWifi : DownloadState

    /** [minutesLeft] null while unknown; [damaged] shows E-DL-03's "Trying again" while the next mirror runs. */
    data class Downloading(
        val doneMb: Int,
        val minutesLeft: Int?,
        val onWifi: Boolean = true,
        val damaged: Boolean = false,
    ) : DownloadState

    /** The system paused it (no network that may be used); it resumes by itself. */
    data class Paused(val doneMb: Int) : DownloadState

    data object Verifying : DownloadState

    data object Installing : DownloadState

    /** E-DL-01: checked before starting, so nothing was downloaded. */
    data class NotEnoughSpace(val neededMb: Int) : DownloadState

    /** E-DL-04, or E-DL-03 on the last mirror: partial files are already gone. */
    data object Failed : DownloadState

    /** VO3: the benchmark, at most 15 s with the screen on; [fraction] done, [secondsLeft] to go. */
    data class Testing(val fraction: Float, val secondsLeft: Int) : DownloadState

    /** E-DL-05 after the download: Kokoro's GPU engine would not start here; its file is gone (owner, 8 Dec 2026). */
    data object NotCompatible : DownloadState

    /** VO3: the voice's engine is starting, before the 15 s of the test (owner, 8 Dec 2026). */
    data object StartingVoice : DownloadState

    /** VO3: thermal SEVERE or worse; the test waits and says so. */
    data object CoolingDown : DownloadState

    /** VO3: a natural voice is reading a book; the test waits for a pause (owner, 7 Dec 2026). */
    data object WaitingToTest : DownloadState

    /** VO3 result: the measured [tier]; Live at 1.0x is offered as the default (F05). */
    data class Ready(val tier: VoiceTier) : DownloadState
}

/** VO2: the download's [state], the voice's [sizeMb], and whether mobile data is allowed for it. */
@Immutable
data class VoiceDownloadUiState(
    val state: DownloadState,
    val sizeMb: Int,
    val mobileData: Boolean = false,
    /** Natural (Kokoro) or Natural, lighter (Phonon): the card's description. */
    val kind: VoiceKind = VoiceKind.Natural,
)

/** VO2 events. */
@Immutable
data class VoiceDownloadActions(
    val onBack: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onMobileData: (Boolean) -> Unit = {},
    val onOpenStorage: () -> Unit = {},
    val onNotNow: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDetails: () -> Unit = {},
    val onMakeDefault: () -> Unit = {},
    val onKeepCurrent: () -> Unit = {},
)

/**
 * VO2 Natural voice (F05): one card with the voice's tile, what is happening and its size, then
 * what fits the state: the progress with Cancel (the system's downloaders cannot pause, owner 7 Dec
 * 2026; it pauses by itself without a network and resumes); E-DL-02 and the mobile data
 * switch; E-DL-01 with Open storage; E-DL-04 with Retry and Details. Nothing half-installed is used.
 */
@Composable
fun VoiceDownloadScreen(state: VoiceDownloadUiState, actions: VoiceDownloadActions, modifier: Modifier = Modifier) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.download_title), onBack = actions.onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Dimens.screenMargin, end = Dimens.screenMargin, top = Spacing.space2),
            verticalArrangement = Arrangement.spacedBy(Spacing.space3),
        ) {
            DownloadCard(state, actions)
            val s = state.state
            if (s is DownloadState.Downloading && s.onWifi) {
                VoiceReason(
                    stringResource(R.string.download_on_wifi),
                    Modifier.padding(horizontal = Spacing.space1),
                    icon = AppIcon.Wifi,
                    muted = true,
                )
            }
        }
    }
}

@Composable
private fun DownloadCard(ui: VoiceDownloadUiState, actions: VoiceDownloadActions) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = BorderStroke(ComponentDimens.hairline, colors.outlineVariant),
    ) {
        Column(Modifier.padding(Spacing.space4), verticalArrangement = Arrangement.spacedBy(Spacing.space3)) {
            DownloadHeader(ui)
            DownloadBody(ui, actions)
        }
    }
}

/** The `deep` tile with the coral voice icon, the state in `title`, then the voice, its size and "works offline". */
@Composable
private fun DownloadHeader(ui: VoiceDownloadUiState) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space3), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(ComponentDimens.voiceTile).background(AppTheme.extended.deep, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(AppIcon.GraphicEq.res), null, tint = AppTheme.extended.coral)
        }
        Column(Modifier.weight(1f)) {
            Text(
                ui.state.title(),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
            )
            val sep = stringResource(R.string.voice_details_separator)
            Text(
                listOf(
                    stringResource(ui.kind.about),
                    stringResource(R.string.voice_size, ui.sizeMb),
                    stringResource(R.string.voice_works_offline),
                ).joinToString(sep),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DownloadBody(ui: VoiceDownloadUiState, actions: VoiceDownloadActions) {
    when (val s = ui.state) {
        DownloadState.WaitingForWifi -> {
            VoiceReason(stringResource(R.string.error_dl_02), icon = AppIcon.Wifi)
            SwitchRow(
                stringResource(R.string.download_mobile_data),
                ui.mobileData,
                actions.onMobileData,
                horizontalPadding = 0.dp,
            )
        }
        is DownloadState.Downloading -> {
            MbProgress(s.doneMb, ui.sizeMb, timeLeft(s.minutesLeft))
            if (s.damaged) VoiceReason(stringResource(R.string.error_dl_03))
            OutlineButton(stringResource(R.string.action_cancel), actions.onCancel, Modifier.fillMaxWidth())
        }
        is DownloadState.Paused -> {
            MbProgress(s.doneMb, ui.sizeMb, null)
            OutlineButton(stringResource(R.string.action_cancel), actions.onCancel, Modifier.fillMaxWidth())
        }
        DownloadState.Verifying, DownloadState.Installing -> MbProgress(ui.sizeMb, ui.sizeMb, null)
        is DownloadState.NotEnoughSpace -> {
            VoiceReason(stringResource(R.string.error_dl_01, s.neededMb), danger = true)
            Buttons(
                stringResource(R.string.action_open_storage),
                null,
                actions.onOpenStorage,
                R.string.action_not_now,
                actions.onNotNow,
            )
        }
        is DownloadState.Testing, DownloadState.StartingVoice, DownloadState.CoolingDown,
        DownloadState.WaitingToTest, is DownloadState.Ready ->
            TestBody(s, actions)
        DownloadState.NotCompatible -> VoiceReason(stringResource(R.string.error_dl_05)) // as VO1 shows it
        DownloadState.Failed -> {
            VoiceReason(stringResource(R.string.error_dl_04), danger = true)
            Buttons(
                stringResource(R.string.action_retry),
                null,
                actions.onRetry,
                R.string.action_details,
                actions.onDetails,
            )
        }
    }
}

@Composable
private fun timeLeft(minutes: Int?): String? = when {
    minutes == null -> null
    minutes < 1 -> stringResource(R.string.download_under_a_minute)
    else -> pluralStringResource(R.plurals.download_minutes_left, minutes, minutes)
}

/** VO3: the test's progress and time left; while hot, why it waits; then the result and its choice. */
@Composable
private fun TestBody(state: DownloadState, actions: VoiceDownloadActions) {
    when (state) {
        is DownloadState.Testing -> DownloadProgress(
            state.fraction,
            pluralStringResource(R.plurals.test_progress_description, state.secondsLeft, state.secondsLeft),
            pluralStringResource(R.plurals.test_seconds_left, state.secondsLeft, state.secondsLeft),
            null,
        )
        DownloadState.CoolingDown -> VoiceReason(stringResource(R.string.test_cooling), icon = AppIcon.Thermostat)
        DownloadState.WaitingToTest -> VoiceReason(stringResource(R.string.test_wait_listening))
        DownloadState.StartingVoice -> VoiceReason(stringResource(R.string.test_starting))
        is DownloadState.Ready -> {
            VoiceTags(state.tier)
            // Live at any speed is live up to the top speed (audit UI-06, owner 10 Dec 2026): it gets the live
            // sentence and Make default, not the prepares-ahead ones.
            val live = state.tier as? VoiceTier.LiveUpTo
                ?: VoiceTier.LiveUpTo(Tiers.MAX_TENTHS / TENTHS_PER_X).takeIf { state.tier == VoiceTier.AnySpeed }
            Text(
                if (live != null) {
                    stringResource(R.string.test_result_live, live.limit)
                } else {
                    stringResource(R.string.test_result_ahead)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            // F05: offered as the default only when Live at 1.0x; prepare-ahead only is never made default.
            if (live != null && live.limit >= 1f) {
                Buttons(
                    stringResource(R.string.action_make_default),
                    null,
                    actions.onMakeDefault,
                    R.string.action_keep_current,
                    actions.onKeepCurrent,
                )
            } else {
                PrimaryButton(stringResource(R.string.action_done), actions.onKeepCurrent, Modifier.fillMaxWidth())
            }
        }
        else -> Unit
    }
}

/** "144 of 351 MB · 41%" under the bar, and [right]. */
@Composable
private fun MbProgress(doneMb: Int, totalMb: Int, right: String?) {
    val fraction = if (totalMb > 0) (doneMb.toFloat() / totalMb).coerceIn(0f, 1f) else 0f
    val percent = (fraction * PERCENT).toInt()
    DownloadProgress(
        fraction,
        stringResource(R.string.download_progress_description, percent),
        stringResource(R.string.download_progress, doneMb, totalMb, percent),
        right,
    )
}

/** An 8 dp bar (`rule` track, `progress` fill) spoken as [label]; [left] and [right] in muted captions. */
@Composable
private fun DownloadProgress(fraction: Float, label: String, left: String, right: String?) {
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(ComponentDimens.downloadBar)
                .clip(RoundedCornerShape(ComponentDimens.downloadBar / 2))
                .background(MaterialTheme.colorScheme.outlineVariant)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                },
        ) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(AppTheme.extended.progress))
        }
        // The time left sits at the end, or wraps under at large text.
        FlowRow(
            Modifier.fillMaxWidth().padding(top = ComponentDimens.inlineIconGap),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                left,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                modifier = Modifier.padding(end = Spacing.space3),
            )
            if (right != null) Text(right, style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/**
 * The main button across the card's width, the quiet one at its end. At font scale 130% and above
 * they stack, the quiet one under the main one at the end, so neither word breaks.
 */
@Composable
private fun Buttons(
    main: String,
    icon: AppIcon?,
    onMain: () -> Unit,
    quiet: Int,
    onQuiet: () -> Unit,
) {
    val first = @Composable { m: Modifier -> PrimaryButton(main, onMain, m, icon = icon) }
    if (LocalDensity.current.fontScale >= STACK_FONT_SCALE) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            first(Modifier.fillMaxWidth())
            TextLinkButton(stringResource(quiet), onQuiet)
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            first(Modifier.weight(1f))
            TextLinkButton(stringResource(quiet), onQuiet)
        }
    }
}

@Composable
private fun DownloadState.title(): String = when (this) {
    DownloadState.WaitingForWifi -> stringResource(R.string.download_waiting_wifi)
    is DownloadState.Downloading -> stringResource(R.string.download_downloading)
    is DownloadState.Paused -> stringResource(R.string.download_paused_at, doneMb)
    DownloadState.Verifying -> stringResource(R.string.download_verifying)
    DownloadState.Installing -> stringResource(R.string.download_installing)
    is DownloadState.NotEnoughSpace -> stringResource(R.string.download_no_space)
    DownloadState.Failed -> stringResource(R.string.download_failed)
    DownloadState.NotCompatible -> stringResource(R.string.download_title)
    is DownloadState.Testing -> stringResource(R.string.test_running)
    DownloadState.CoolingDown -> stringResource(R.string.cooling_down)
    DownloadState.WaitingToTest, DownloadState.StartingVoice -> stringResource(R.string.test_running)
    is DownloadState.Ready -> stringResource(R.string.test_ready)
}

private const val PERCENT = 100
private const val STACK_FONT_SCALE = 1.3f

private const val TENTHS_PER_X = 10f
