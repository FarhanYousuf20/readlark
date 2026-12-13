// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.NavRow
import com.publicshare.readlark.ui.components.SectionLabel
import com.publicshare.readlark.ui.components.SwitchRow
import com.publicshare.readlark.ui.components.TextSegmentedSwitch
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import com.publicshare.readlark.ui.theme.Spacing

/** F09 Theme: System (FR-SET-01 default), Light or Dark. */
enum class ThemeSetting { System, Light, Dark }

/**
 * ST1: the chosen [voice] and what it measured ([tier]), the [defaultSpeed] for new books, the
 * [theme], the three privacy switches (all off by default), and the space the voice and the
 * listening cache use, in MB.
 */
@Immutable
data class SettingsUiState(
    val voice: VoiceKind,
    val tier: VoiceTier,
    val defaultSpeed: Float = 1.0f,
    val theme: ThemeSetting = ThemeSetting.System,
    val hideTitle: Boolean = false,
    val noBackup: Boolean = false,
    val mobileData: Boolean = false,
    val voiceMb: Int = 0,
    val cacheMb: Int = 0,
)

/** ST1 events; every change applies at once (F09). */
@Immutable
data class SettingsActions(
    val onBack: () -> Unit = {},
    val onVoice: () -> Unit = {},
    val onDefaultSpeed: () -> Unit = {},
    val onTheme: (ThemeSetting) -> Unit = {},
    val onHideTitle: (Boolean) -> Unit = {},
    val onNoBackup: (Boolean) -> Unit = {},
    val onMobileData: (Boolean) -> Unit = {},
    val onStorage: () -> Unit = {},
    val onDiagnostics: () -> Unit = {},
    val onAbout: () -> Unit = {},
)

/**
 * ST1 Settings (F09): all settings on one screen in four groups. No account, no analytics switch
 * and no notification setting, because none of those exist. Text size lives in the Reader.
 */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.settings_title), onBack = actions.onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            SectionLabel(stringResource(R.string.settings_listening))
            NavRow(
                AppIcon.GraphicEq,
                stringResource(R.string.settings_voice),
                actions.onVoice,
                supporting = voiceSummary(state),
            )
            NavRow(
                AppIcon.Schedule,
                stringResource(R.string.settings_default_speed),
                actions.onDefaultSpeed,
                supporting = stringResource(R.string.settings_default_speed_helper, state.defaultSpeed),
                value = stringResource(R.string.speed_value, state.defaultSpeed),
            )
            SectionLabel(stringResource(R.string.settings_appearance))
            TextSegmentedSwitch(
                listOf(
                    stringResource(R.string.theme_system),
                    stringResource(R.string.theme_light),
                    stringResource(R.string.theme_dark),
                ),
                selected = state.theme.ordinal,
                onSelect = { actions.onTheme(ThemeSetting.entries[it]) },
                groupLabel = stringResource(R.string.settings_theme),
                modifier = Modifier.padding(
                    start = Spacing.space4,
                    end = Spacing.space4,
                    top = Spacing.space1,
                    bottom = Spacing.space2,
                ),
            )
            PrivacyGroup(state, actions)
            SectionLabel(stringResource(R.string.settings_more))
            NavRow(
                AppIcon.Folder,
                stringResource(R.string.settings_storage),
                actions.onStorage,
                supporting = if (state.voiceMb > 0) {
                    stringResource(R.string.settings_storage_summary, state.voiceMb, state.cacheMb)
                } else {
                    stringResource(R.string.settings_storage_cache, state.cacheMb)
                },
            )
            NavRow(AppIcon.Info, stringResource(R.string.settings_diagnostics), actions.onDiagnostics)
            NavRow(AppIcon.Favorite, stringResource(R.string.settings_about), actions.onAbout)
        }
    }
}

@Composable
private fun PrivacyGroup(state: SettingsUiState, actions: SettingsActions) {
    SectionLabel(stringResource(R.string.settings_privacy))
    SwitchRow(
        stringResource(R.string.settings_hide_title),
        state.hideTitle,
        actions.onHideTitle,
        icon = AppIcon.Lock,
        supporting = stringResource(R.string.settings_hide_title_helper),
    )
    SwitchRow(
        stringResource(R.string.settings_no_backup),
        state.noBackup,
        actions.onNoBackup,
        icon = AppIcon.Shield,
        supporting = stringResource(R.string.settings_no_backup_helper),
    )
    SwitchRow(
        stringResource(R.string.settings_mobile_data),
        state.mobileData,
        actions.onMobileData,
        icon = AppIcon.Wifi,
    )
}

/** "Natural · live up to 1.4x": the voice and its measured live limit, never more than measured (I8). */
@Composable
private fun voiceSummary(state: SettingsUiState): String {
    val name = stringResource(
        when (state.voice) {
            VoiceKind.Natural -> R.string.voice_natural
            VoiceKind.NaturalLighter -> R.string.voice_natural_lighter
            VoiceKind.Phone -> R.string.voice_phone
        },
    )
    return when (val t = state.tier) {
        is VoiceTier.LiveUpTo -> stringResource(R.string.settings_voice_live, name, t.limit)
        VoiceTier.AnySpeed -> stringResource(R.string.settings_voice_any_speed, name)
        VoiceTier.AheadOnly -> stringResource(R.string.settings_voice_ahead, name)
    }
}
