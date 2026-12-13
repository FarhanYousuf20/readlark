// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.Banner
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.OutlineButton
import com.publicshare.readlark.ui.components.StatusTag
import com.publicshare.readlark.ui.components.StatusTagKind
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.components.VoiceCard
import com.publicshare.readlark.ui.components.VoiceReason
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/** The voices F05 knows: Kokoro ("Natural"), Phonon ("Natural, lighter") and the phone's own. */
enum class VoiceKind { Natural, NaturalLighter, Phone }

/** Whether a voice can be chosen now (F05 states). */
enum class VoiceAvailability { Installed, NotInstalled, Unsupported, Failed }

/** What the benchmark measured for an installed voice on this phone (§11 tiers, I8). */
@Immutable
sealed interface VoiceTier {
    data object AnySpeed : VoiceTier

    data class LiveUpTo(val limit: Float) : VoiceTier

    data object AheadOnly : VoiceTier
}

/** One VO1 card: the [kind], its download [sizeMb] (null for the phone voice), and what it can do. */
@Immutable
data class VoiceOption(
    val kind: VoiceKind,
    val availability: VoiceAvailability,
    val sizeMb: Int? = null,
    val tier: VoiceTier? = null,
)

/** VO1: the [voices] in order, the [selected] one, and the space their files use (null if none). */
@Immutable
data class VoicesUiState(
    val voices: List<VoiceOption>,
    val selected: VoiceKind,
    val filesMb: Int? = null,
)

/** VO1 events. Choosing a voice never starts playback (I5). */
@Immutable
data class VoicesActions(
    val onBack: () -> Unit = {},
    val onSelect: (VoiceKind) -> Unit = {},
    val onDownload: (VoiceKind) -> Unit = {},
    val onTryAgain: (VoiceKind) -> Unit = {},
    val onTestAgain: () -> Unit = {},
)

/**
 * VO1 Voices (F05): the voices tested on this phone, each with its honest live limit, as a radio
 * group; "Prepares ahead" explained when a card says it; then the space voice files use and Test
 * again (VO3). An unsupported phone shows Natural muted with E-DL-05 and no button (F05-AT02).
 */
@Composable
fun VoicesScreen(state: VoicesUiState, actions: VoicesActions, modifier: Modifier = Modifier) {
    val tested = state.voices.any { it.kind != VoiceKind.Phone && it.availability == VoiceAvailability.Installed }
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.voices_title), onBack = actions.onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.screenMargin),
        ) {
            Text(
                stringResource(if (tested) R.string.voices_intro else R.string.voices_intro_short),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val group = stringResource(R.string.voices_group)
            Column(
                Modifier
                    .padding(top = Spacing.space4)
                    .selectableGroup()
                    .semantics { contentDescription = group },
                verticalArrangement = Arrangement.spacedBy(Spacing.space3),
            ) {
                state.voices.forEach { VoiceOptionCard(it, it.kind == state.selected, actions) }
            }
            if (state.voices.any { it.tier is VoiceTier.LiveUpTo || it.tier == VoiceTier.AheadOnly }) {
                AheadBanner(Modifier.padding(top = Spacing.space4))
            }
        }
        if (state.filesMb != null) VoicesFooter(state.filesMb, actions.onTestAgain)
    }
}

@Composable
private fun VoiceOptionCard(voice: VoiceOption, selected: Boolean, actions: VoicesActions) {
    val sep = stringResource(R.string.voice_details_separator)
    val details = buildList {
        add(stringResource(voice.kind.about))
        if (voice.sizeMb != null) add(stringResource(R.string.voice_size, voice.sizeMb))
        if (voice.kind == VoiceKind.Phone) add(stringResource(R.string.voice_always_available))
        if (voice.sizeMb != null && voice.availability == VoiceAvailability.Installed) {
            add(stringResource(R.string.voice_installed))
        }
    }.joinToString(sep)
    VoiceCard(
        stringResource(voice.kind.label),
        details,
        selected,
        selectable = voice.availability == VoiceAvailability.Installed,
        onSelect = { actions.onSelect(voice.kind) },
        unsupported = voice.availability == VoiceAvailability.Unsupported,
    ) {
        when (voice.availability) {
            VoiceAvailability.Installed -> voice.tier?.let { VoiceTags(it, Modifier.padding(top = Spacing.space2)) }
            VoiceAvailability.NotInstalled -> OutlineButton(
                stringResource(R.string.action_download),
                { actions.onDownload(voice.kind) },
                Modifier.padding(top = Spacing.space3),
                icon = AppIcon.Download,
            )
            VoiceAvailability.Unsupported ->
                VoiceReason(stringResource(R.string.error_dl_05), Modifier.padding(top = Spacing.space2))
            VoiceAvailability.Failed -> FailedLine { actions.onTryAgain(voice.kind) }
        }
    }
}

/** The benchmark's verdict as tags: Live up to 1.4x and Prepares ahead above, or one tag. */
@Composable
internal fun VoiceTags(tier: VoiceTier, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        verticalArrangement = Arrangement.spacedBy(Spacing.space2),
    ) {
        when (tier) {
            VoiceTier.AnySpeed -> StatusTag(StatusTagKind.Live, stringResource(R.string.voice_tag_any_speed))
            is VoiceTier.LiveUpTo -> {
                StatusTag(StatusTagKind.Live, stringResource(R.string.voice_tag_live_up_to, tier.limit))
                StatusTag(StatusTagKind.Ahead, stringResource(R.string.voice_tag_ahead_above))
            }
            VoiceTier.AheadOnly -> StatusTag(StatusTagKind.Ahead, stringResource(R.string.voice_tag_ahead_only))
        }
    }
}

/** F05 engine fell back: "Paused after a problem" with Try again. */
@Composable
private fun FailedLine(onTryAgain: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = Spacing.space1),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StatusTag(StatusTagKind.Unavailable, stringResource(R.string.voice_paused_problem))
        TextLinkButton(stringResource(R.string.action_try_again), onTryAgain)
    }
}

@Composable
private fun AheadBanner(modifier: Modifier = Modifier) {
    val message = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.voices_ahead_lead)) }
        append(" ")
        append(stringResource(R.string.voices_ahead_rest))
    }
    Banner(message, BannerKind.Info, modifier)
}

@Composable
private fun VoicesFooter(filesMb: Int, onTestAgain: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = Dimens.screenMargin, end = Spacing.space1, top = Spacing.space2, bottom = Spacing.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.voices_files_use, filesMb),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextLinkButton(stringResource(R.string.action_test_again), onTestAgain)
    }
}

internal val VoiceKind.label: Int
    get() = when (this) {
        VoiceKind.Natural -> R.string.voice_natural
        VoiceKind.NaturalLighter -> R.string.voice_natural_lighter
        VoiceKind.Phone -> R.string.voice_phone
    }

internal val VoiceKind.about: Int
    get() = when (this) {
        VoiceKind.Natural -> R.string.voice_about_natural
        VoiceKind.NaturalLighter -> R.string.voice_about_lighter
        VoiceKind.Phone -> R.string.voice_about_phone
    }
