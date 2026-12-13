// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.ui.screens.settings.SettingsUiState
import com.publicshare.readlark.ui.screens.settings.ThemeSetting
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceTier

private const val LIVE_LIMIT = 1.4f
private const val DEFAULT_SPEED = 1.2f
private const val VOICE_MB = 351
private const val CACHE_MB = 212

/** ST1-settings: Natural live up to 1.4x, 1.2x for new books, System theme, switches off. */
internal val settings = SettingsUiState(
    VoiceKind.Natural,
    VoiceTier.LiveUpTo(LIVE_LIMIT),
    defaultSpeed = DEFAULT_SPEED,
    voiceMb = VOICE_MB,
    cacheMb = CACHE_MB,
)

/** ST1 with the phone voice, Dark theme and every switch on. */
internal val settingsAllOn = SettingsUiState(
    VoiceKind.Phone,
    VoiceTier.AnySpeed,
    theme = ThemeSetting.Dark,
    hideTitle = true,
    noBackup = true,
    mobileData = true,
    cacheMb = CACHE_MB,
)
