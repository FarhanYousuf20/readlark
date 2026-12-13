// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import java.io.IOException
import kotlinx.coroutines.flow.flowOf
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import com.publicshare.readlark.data.settings.Footnotes
import com.publicshare.readlark.data.settings.ReadingMode
import com.publicshare.readlark.data.settings.Settings
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.data.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** P4-01: settings start at the F09/A3 defaults, persist, and never read back out of range. */
class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun withStore(
        file: File = File(tmp.root, "settings.preferences_pb"),
        block: suspend (SettingsStore) -> Unit,
    ) {
        val dispatcher = StandardTestDispatcher()
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        runTest(dispatcher) { block(SettingsStore(store)) }
        scope.cancel()
    }

    @Test fun aWriteOnAFullDiskLeavesTheSettingsAndDoesNotThrow() = runTest {
        // Crash and ANR audit: DataStore's edit throws IOException when its file cannot be written.
        val full = object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                throw IOException("no space")
        }
        SettingsStore(full).update { it.copy(listenedSecondsTotal = 60) } // no exception reaches the caller
    }

    @Test fun defaultsMatchTheSpecs() = withStore { store ->
        val s = store.current()
        assertEquals(ThemeMode.SYSTEM, s.theme)
        assertEquals(10, s.speedTenths)
        assertEquals(30, s.skipSeconds)
        assertEquals(18, s.reflowFontSp)
        assertEquals(ReadingMode.PAGE, s.readingMode)
        assertEquals(true, s.downloadsWifiOnly)
        assertEquals(Footnotes.END_OF_PAGE, s.footnotes)
        assertEquals(false, s.hideTitleOnLockScreen)
        assertEquals(false, s.keepLibraryOutOfBackups)
        assertEquals(false, s.firstRunDone)
    }

    @Test fun changesPersist() = withStore { store ->
        store.update { it.copy(theme = ThemeMode.DARK, speedTenths = 12, hideTitleOnLockScreen = true) }
        val s = store.current()
        assertEquals(ThemeMode.DARK, s.theme)
        assertEquals(12, s.speedTenths)
        assertEquals(true, s.hideTitleOnLockScreen)
    }

    @Test fun valuesAreClampedOnWrite() = withStore { store ->
        store.update { it.copy(speedTenths = 99, reflowFontSp = 19, skipSeconds = 7, sleepLastPreset = "90") }
        val s = store.current()
        assertEquals(Settings.SPEED_MAX, s.speedTenths)
        assertEquals(18, s.reflowFontSp)
        assertEquals(30, s.skipSeconds)
        assertEquals(null, s.sleepLastPreset)
    }

    @Test fun aDamagedFileReadsAsDefaults() {
        val file = File(tmp.root, "settings.preferences_pb").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        withStore(file) { store ->
            assertEquals(Settings(), store.current())
        }
    }

    /** Values written by another version (or damaged): unknown names and out-of-range numbers. */
    @Test fun storedValuesFromAnotherVersionReadSafely() {
        val dispatcher = StandardTestDispatcher()
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val raw = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tmp.root, "raw.preferences_pb") },
        )
        runTest(dispatcher) {
            raw.edit {
                it[stringPreferencesKey("theme")] = "SEPIA"
                it[intPreferencesKey("speedTenths")] = 2
                it[stringPreferencesKey("readingMode")] = "REFLOW"
            }
            val s = SettingsStore(raw).current()
            assertEquals(ThemeMode.SYSTEM, s.theme)
            assertEquals(Settings.SPEED_MIN, s.speedTenths)
            assertEquals(ReadingMode.REFLOW, s.readingMode)
        }
        scope.cancel()
    }
}
