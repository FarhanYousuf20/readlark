// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import com.publicshare.readlark.data.settings.SettingsStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Debug builds only: device tests reach the app's own singletons (one DataStore per file, per process). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DebugEntryPoint {
    fun settings(): SettingsStore
}
