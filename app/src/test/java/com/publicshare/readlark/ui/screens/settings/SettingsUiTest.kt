// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import com.publicshare.readlark.data.settings.Settings
import com.publicshare.readlark.data.settings.ThemeMode
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ST1 from the stored settings (F09): defaults, the switches, the theme and the voice's tier. */
class SettingsUiTest {
    @Test fun defaultsAreAllOffAndSystemTheme() {
        val s = SettingsUi.state(Settings(), null, 0)
        assertEquals(ThemeSetting.System, s.theme)
        assertFalse(s.hideTitle)
        assertFalse(s.noBackup)
        assertFalse("Wi-Fi only by default", s.mobileData)
        assertEquals(1.0f, s.defaultSpeed)
    }

    @Test fun storedValuesShow() {
        val stored = Settings(
            theme = ThemeMode.DARK,
            hideTitleOnLockScreen = true,
            keepLibraryOutOfBackups = true,
            downloadsWifiOnly = false,
            speedTenths = 15,
        )
        val s = SettingsUi.state(stored, null, 3L * 1_048_576)
        assertEquals(ThemeSetting.Dark, s.theme)
        assertTrue(s.hideTitle && s.noBackup && s.mobileData)
        assertEquals(1.5f, s.defaultSpeed)
        assertEquals(3, s.cacheMb)
    }

    @Test fun themeRoundTrips() {
        ThemeSetting.entries.forEach { assertEquals(it, SettingsUi.settingOf(SettingsUi.modeOf(it))) }
    }

    @Test fun theVoicesTierIsHonest() {
        assertEquals("unmeasured: live up to 1.0x (I8)", VoiceTier.LiveUpTo(1f), SettingsUi.tierOf(null))
        assertEquals(VoiceTier.AnySpeed, SettingsUi.tierOf(10.0))
        assertTrue(SettingsUi.tierOf(1.5) is VoiceTier.LiveUpTo)
    }
}
