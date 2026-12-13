// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.R
import com.publicshare.readlark.data.settings.Settings
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.data.settings.ThemeMode
import com.publicshare.readlark.navigation.SettingsModel
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.playback.DocumentAudio
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.ui.screens.player.SpeedSheetState
import com.publicshare.readlark.ui.screens.reader.speedSheetState
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.publicshare.readlark.ui.screens.voices.label
import com.publicshare.readlark.voice.VoiceCatalog
import com.publicshare.readlark.voice.VoiceNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * ST1 on DataStore (F09, P4-13a). Every change applies at once: the theme recolours in place, Hide
 * title reaches the media session at once (F03), the backup switch takes effect at the next start
 * (P4-13c), and the default speed applies to books opened for the first time. The voice row shows
 * the phone voice and what it measured while a book is loaded (I8); Phase 5 adds the natural voice.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    player: PlayerConnection,
    audio: DocumentAudio,
    @ApplicationContext context: Context,
    voiceNow: VoiceNow,
    catalog: VoiceCatalog,
) : ViewModel(), SettingsModel {
    private val rate = player.state.map { it?.rate }
    private val voice = voiceNow.kind().onStart { emit(VoiceKind.Phone) }

    /**
     * The cache and the voices on disk, read again each time the screen comes back (from Storage or
     * Voices, where they change), off Main (audit UI-08).
     */
    private val sizes = voice.map {
        withContext(Dispatchers.IO) {
            audio.totalBytes() to (catalog.installedBytes() / SettingsUi.BYTES_PER_MB).toInt()
        }
    }

    override val state: StateFlow<SettingsUiState> = combine(settings.settings, rate, voice, sizes) { s, r, v, size ->
        SettingsUi.state(s, r, size.first, v, size.second)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), SettingsUi.state(Settings(), null, 0))

    override val speed: StateFlow<SpeedSheetState> = combine(settings.settings, rate, voice) { s, r, v ->
        speedSheetState(s.speedTenths, r, null, context.getString(v.label))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, speedSheetState(Settings.SPEED_DEFAULT, null, null, ""))

    override fun onTheme(theme: ThemeSetting) = change { it.copy(theme = SettingsUi.modeOf(theme)) }

    override fun onHideTitle(on: Boolean) = change { it.copy(hideTitleOnLockScreen = on) }

    override fun onNoBackup(on: Boolean) = change { it.copy(keepLibraryOutOfBackups = on) }

    override fun onMobileData(on: Boolean) = change { it.copy(downloadsWifiOnly = !on) }

    override fun onDefaultSpeed(speed: Float) = change {
        it.copy(speedTenths = (speed * TENTHS).roundToInt().coerceIn(Tiers.MIN_TENTHS, Tiers.MAX_TENTHS))
    }

    private fun change(transform: (Settings) -> Settings) {
        viewModelScope.launch { settings.update(transform) }
    }

    private companion object {
        const val TENTHS = 10f
    }
}

/** ST1's state from the stored settings (pure, for tests). */
object SettingsUi {
    fun state(
        s: Settings,
        rate: Double?,
        cacheBytes: Long,
        voice: VoiceKind = VoiceKind.Phone,
        voiceMb: Int = 0,
    ) = SettingsUiState(
        voice = voice,
        tier = tierOf(rate),
        defaultSpeed = s.speedTenths / TENTHS,
        theme = settingOf(s.theme),
        hideTitle = s.hideTitleOnLockScreen,
        noBackup = s.keepLibraryOutOfBackups,
        mobileData = !s.downloadsWifiOnly,
        voiceMb = voiceMb,
        cacheMb = (cacheBytes / BYTES_PER_MB).toInt(),
    )

    /** What the voice can do live (I8): any speed, live up to a limit, or prepared ahead only. */
    fun tierOf(rate: Double?): VoiceTier {
        val limit = Tiers.liveLimitTenths(rate)
        return when {
            limit == null -> VoiceTier.AheadOnly
            limit >= Tiers.MAX_TENTHS -> VoiceTier.AnySpeed
            else -> VoiceTier.LiveUpTo(limit / TENTHS)
        }
    }

    fun settingOf(mode: ThemeMode) = when (mode) {
        ThemeMode.SYSTEM -> ThemeSetting.System
        ThemeMode.LIGHT -> ThemeSetting.Light
        ThemeMode.DARK -> ThemeSetting.Dark
    }

    fun modeOf(setting: ThemeSetting) = when (setting) {
        ThemeSetting.System -> ThemeMode.SYSTEM
        ThemeSetting.Light -> ThemeMode.LIGHT
        ThemeSetting.Dark -> ThemeMode.DARK
    }

    private const val TENTHS = 10f
    const val BYTES_PER_MB = 1_048_576L
}
