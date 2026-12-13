// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import android.content.Context
import com.publicshare.readlark.dev.DevOverrideState
import com.publicshare.readlark.dev.DevOverrides
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The demo menu's overrides, kept across restarts (the 32-bit gate must hold before an engine
 * loads). Kept in `cacheDir` like every non-essential file (I9); clearing the cache resets them.
 */
@Singleton
class DebugDevOverrides @Inject constructor(@ApplicationContext context: Context) : DevOverrides {
    private val file = File(context.cacheDir, FILE_NAME)
    private val flow = MutableStateFlow(load(file))
    override val state: StateFlow<DevOverrideState> = flow.asStateFlow()

    fun update(transform: (DevOverrideState) -> DevOverrideState) {
        flow.update(transform)
        save(file, flow.value)
    }

    fun reset() = update { DevOverrideState() }

    companion object {
        const val FILE_NAME = "debug-overrides.properties"

        internal fun load(file: File): DevOverrideState {
            if (!file.isFile) return DevOverrideState()
            val p = Properties().apply { file.inputStream().use(::load) }
            return DevOverrideState(
                fakeSynthRealTimeFactor = p.getProperty("fakeSynthR")?.toDoubleOrNull(),
                thermalStatus = p.getProperty("thermal")?.toIntOrNull(),
                force32Bit = p.getProperty("force32Bit").toBoolean(),
                forceLowRam = p.getProperty("forceLowRam").toBoolean(),
                forceNoGpu = p.getProperty("forceNoGpu").toBoolean(),
                kokoroTargetBucket = p.getProperty("targetBucket")?.toIntOrNull(),
                pipelineVersionBump = p.getProperty("pipelineBump")?.toIntOrNull() ?: 0,
                clockOffsetMillis = p.getProperty("clockOffset")?.toLongOrNull() ?: 0,
                zoneId = p.getProperty("zone"),
                failPageRenders = p.getProperty("failPages").toBoolean(),
                voiceMirrors = p.getProperty("voiceMirrors")?.split(',')?.filter(String::isNotEmpty)
                    ?.takeIf(List<String>::isNotEmpty),
            )
        }

        internal fun save(file: File, s: DevOverrideState) {
            val p = Properties()
            s.fakeSynthRealTimeFactor?.let { p["fakeSynthR"] = it.toString() }
            s.thermalStatus?.let { p["thermal"] = it.toString() }
            p["force32Bit"] = s.force32Bit.toString()
            p["forceLowRam"] = s.forceLowRam.toString()
            p["forceNoGpu"] = s.forceNoGpu.toString()
            s.kokoroTargetBucket?.let { p["targetBucket"] = it.toString() }
            p["pipelineBump"] = s.pipelineVersionBump.toString()
            p["clockOffset"] = s.clockOffsetMillis.toString()
            s.zoneId?.let { p["zone"] = it }
            p["failPages"] = s.failPageRenders.toString()
            s.voiceMirrors?.let { p["voiceMirrors"] = it.joinToString(",") } // F11-AT06: kept across restarts
            file.outputStream().use { p.store(it, null) }
        }
    }
}

/** Debug: the menu's overrides. Release binds `DevOverrides.None` instead. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DebugDevOverridesModule {
    @Binds
    abstract fun devOverrides(impl: DebugDevOverrides): DevOverrides
}
