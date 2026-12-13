// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import com.publicshare.readlark.dev.DevOverrides
import com.publicshare.readlark.models.ModelManifest
import com.publicshare.readlark.tts.api.CapabilityGate
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.mediapipe.NaturalEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * This phone against ARCHITECTURE §11.2's gate ([CapabilityGate], shared by F05 and F11): 64-bit
 * userspace and enough RAM, and for Kokoro, which runs only on the GPU (owner, 8 Dec 2026), OpenGL
 * ES 3.1 and no failed GPU start at this app version ([KokoroVerdict]). The debug menu's "32-bit",
 * "low RAM" and "no GPU" switches stand in for such phones.
 */
class DeviceGate @Inject constructor(
    @ApplicationContext private val context: Context,
    private val overrides: DevOverrides,
    private val verdict: KokoroVerdict,
) {
    /** Any natural voice may be offered, downloaded and used. */
    val naturalVoiceAllowed: Boolean get() = CapabilityGate.naturalVoices(is64(), ram())

    /** Kokoro may be offered, downloaded and used: on this phone's GPU, which has not failed to start it. */
    val kokoroAllowed: Boolean get() = CapabilityGate.kokoro(is64(), ram(), glEs()) && !verdict.failed()

    /** [voice] may be offered and used here; the phone's voice always may. */
    fun allows(voice: Voice): Boolean = when (voice) {
        Voice.SYSTEM -> true
        Voice.KOKORO -> kokoroAllowed
        else -> naturalVoiceAllowed
    }

    private fun is64(): Boolean = Process.is64Bit() && !overrides.state.value.force32Bit

    private fun ram(): Long {
        if (overrides.state.value.forceLowRam) return 0
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.totalMem
    }

    private fun glEs(): Int {
        if (overrides.state.value.forceNoGpu) return 0
        return context.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion
    }

    companion object {
        /** Kept for the first-run tests: the natural voice gate. */
        fun allows(is64Bit: Boolean, totalRamBytes: Long): Boolean =
            CapabilityGate.naturalVoices(is64Bit, totalRamBytes)
    }
}

/**
 * Kokoro's GPU engine failed to start on this phone after its download (owner, 8 Dec 2026): it is
 * not compatible until the next app version, which may bring a newer engine or model. One small file
 * in `noBackupFilesDir/engines` (A3) holding the app version; no book data.
 */
@Singleton
class KokoroVerdict(private val dir: File, private val appVersion: String) {
    @Inject constructor(@ApplicationContext context: Context, models: InstalledModels) :
        this(File(context.noBackupFilesDir, "engines"), models.appVersion)

    private val file get() = File(dir, FILE)

    fun failed(): Boolean = runCatching { file.readText() == appVersion }.getOrDefault(false)

    fun markFailed() {
        dir.mkdirs()
        file.writeText(appVersion)
    }

    private companion object {
        const val FILE = "kokoro-gpu.incompatible"
    }
}

/**
 * The benchmark's answer to a rung that would not start: Kokoro runs only on the GPU (owner, 8 Dec
 * 2026), so its failed start after the download makes it not compatible here until the next app
 * version, and its 295 MB file goes. Any other rung is left to the ladder.
 */
class KokoroGpuFailure @Inject constructor(
    private val verdict: KokoroVerdict,
    private val models: InstalledModels,
) {
    fun onStartFailed(provider: EngineProvider): Boolean {
        if (provider.engineId.value != NaturalEngine.KOKORO_GPU.id) return false
        runCatching { verdict.markFailed() } // a full disk: Kokoro is tried again next start, never a crash
        runCatching { models.entries.firstOrNull { it.id == ModelManifest.KOKORO }?.let(models::remove) }
        return true
    }
}
