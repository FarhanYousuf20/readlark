// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The settings in DataStore (`filesDir/datastore/settings.preferences_pb`, backed up). Every change
 * applies at once (F09). Unknown or out-of-range values read back as their defaults, so a restore
 * from an older or newer version never breaks the app.
 */
@Singleton
class SettingsStore @Inject constructor(private val store: DataStore<Preferences>) {
    /** A file that cannot be read gives the defaults rather than a crash in every screen (audit DS-20). */
    val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    /**
     * Applies [change] to the current settings and writes the result in one edit. A write that fails
     * (the disk full, which E-STO-02 tells the listener about elsewhere) leaves the settings as they
     * were instead of crashing whoever asked: listening time, the last book, a switch (crash and ANR audit).
     */
    @Suppress("SwallowedException") // the old settings stay; nothing else to do with a full disk here
    suspend fun update(change: (Settings) -> Settings) {
        try {
            store.edit { prefs -> prefs.write(change(prefs.toSettings()).clamped()) }
        } catch (e: java.io.IOException) {
            Unit
        }
    }
}

private object Keys {
    val theme = stringPreferencesKey("theme")
    val defaultVoiceId = stringPreferencesKey("defaultVoiceId")
    val speedTenths = intPreferencesKey("speedTenths")
    val skipSeconds = intPreferencesKey("skipSeconds")
    val sleepLastPreset = stringPreferencesKey("sleepLastPreset")
    val readingMode = stringPreferencesKey("readingMode")
    val reflowFontSp = intPreferencesKey("reflowFontSp")
    val downloadsWifiOnly = booleanPreferencesKey("downloadsWifiOnly")
    val listenedSecondsTotal = longPreferencesKey("listenedSecondsTotal")
    val donationCardDismissed = booleanPreferencesKey("donationCardDismissed")
    val footnotes = stringPreferencesKey("footnotes")
    val hideTitleOnLockScreen = booleanPreferencesKey("hideTitleOnLockScreen")
    val keepLibraryOutOfBackups = booleanPreferencesKey("keepLibraryOutOfBackups")
    val firstRunDone = booleanPreferencesKey("firstRunDone")
    val naturalVoiceOfferDismissed = booleanPreferencesKey("naturalVoiceOfferDismissed")
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default

internal fun Preferences.toSettings(): Settings {
    val d = Settings()
    return Settings(
        theme = this[Keys.theme].toEnum(d.theme),
        defaultVoiceId = this[Keys.defaultVoiceId],
        speedTenths = this[Keys.speedTenths] ?: d.speedTenths,
        skipSeconds = this[Keys.skipSeconds] ?: d.skipSeconds,
        sleepLastPreset = this[Keys.sleepLastPreset],
        readingMode = this[Keys.readingMode].toEnum(d.readingMode),
        reflowFontSp = this[Keys.reflowFontSp] ?: d.reflowFontSp,
        downloadsWifiOnly = this[Keys.downloadsWifiOnly] ?: d.downloadsWifiOnly,
        listenedSecondsTotal = this[Keys.listenedSecondsTotal] ?: d.listenedSecondsTotal,
        donationCardDismissed = this[Keys.donationCardDismissed] ?: d.donationCardDismissed,
        footnotes = this[Keys.footnotes].toEnum(d.footnotes),
        hideTitleOnLockScreen = this[Keys.hideTitleOnLockScreen] ?: d.hideTitleOnLockScreen,
        keepLibraryOutOfBackups = this[Keys.keepLibraryOutOfBackups] ?: d.keepLibraryOutOfBackups,
        firstRunDone = this[Keys.firstRunDone] ?: d.firstRunDone,
        naturalVoiceOfferDismissed = this[Keys.naturalVoiceOfferDismissed] ?: d.naturalVoiceOfferDismissed,
    ).clamped()
}

private fun MutablePreferences.write(s: Settings) {
    this[Keys.theme] = s.theme.name
    s.defaultVoiceId?.let { this[Keys.defaultVoiceId] = it } ?: remove(Keys.defaultVoiceId)
    this[Keys.speedTenths] = s.speedTenths
    this[Keys.skipSeconds] = s.skipSeconds
    s.sleepLastPreset?.let { this[Keys.sleepLastPreset] = it } ?: remove(Keys.sleepLastPreset)
    this[Keys.readingMode] = s.readingMode.name
    this[Keys.reflowFontSp] = s.reflowFontSp
    this[Keys.downloadsWifiOnly] = s.downloadsWifiOnly
    this[Keys.listenedSecondsTotal] = s.listenedSecondsTotal
    this[Keys.donationCardDismissed] = s.donationCardDismissed
    this[Keys.footnotes] = s.footnotes.name
    this[Keys.hideTitleOnLockScreen] = s.hideTitleOnLockScreen
    this[Keys.keepLibraryOutOfBackups] = s.keepLibraryOutOfBackups
    this[Keys.firstRunDone] = s.firstRunDone
    this[Keys.naturalVoiceOfferDismissed] = s.naturalVoiceOfferDismissed
}
