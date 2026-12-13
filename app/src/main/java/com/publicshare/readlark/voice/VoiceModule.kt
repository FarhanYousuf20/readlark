// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.ModelManifest
import com.publicshare.readlark.models.ModelStore
import com.publicshare.readlark.tts.api.CrashLedger
import com.publicshare.readlark.dev.DevOverrides
import com.publicshare.readlark.tts.api.EngineChoice
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.SynthFailure
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.mediapipe.InstalledModel
import com.publicshare.readlark.tts.mediapipe.MediaPipeProvider
import com.publicshare.readlark.tts.mediapipe.NaturalEngine
import com.publicshare.readlark.tts.system.SystemVoiceProvider
import com.publicshare.readlark.data.settings.SettingsStore
import dagger.Module
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The engine ladder (ARCHITECTURE §11.1): Kokoro on the GPU, Kokoro on the CPU (the same file),
 * Phonon, then the phone's voice. A natural rung is there only when §11.2's gate allows it and its
 * model is installed whole (A3); every engine's crashes are counted (§11.4).
 */
@Module
@InstallIn(SingletonComponent::class)
object VoiceModule {
    /** The voice that reads now, as the Library and Settings name it (audit UI-08); off Main. */
    @Provides
    fun voiceNow(catalog: VoiceCatalog, settings: SettingsStore): VoiceNow = VoiceNow {
        settings.settings.map { catalog.selected().kind }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    @Provides
    @Singleton
    fun crashLedger(@ApplicationContext context: Context): CrashLedger =
        CrashLedger(File(context.noBackupFilesDir, "engines")).also { it.collect() } // §11.4: last run's crashes

    @Provides
    @Singleton
    fun installedModels(@ApplicationContext context: Context): InstalledModels = InstalledModels(context)

    @Provides
    @Singleton
    fun engineRegistry(
        @ApplicationContext context: Context,
        gate: DeviceGate,
        models: InstalledModels,
        ledger: CrashLedger,
        overrides: DevOverrides,
    ): EngineRegistry {
        val app = models.appVersion
        fun natural(engine: NaturalEngine, model: String, allowed: () -> Boolean) =
            CrashInjecting(
                MediaPipeProvider(engine, allowed, { models.installed(model) }, app) {
                    overrides.state.value.kokoroTargetBucket // debug only; release binds DevOverrides.None
                },
                overrides,
            )
        return EngineRegistry(
            listOf(
                // Kokoro on the GPU only (owner, 8 Dec 2026: on the CPU it does not sound good).
                natural(NaturalEngine.KOKORO_GPU, ModelManifest.KOKORO) { gate.kokoroAllowed },
                natural(NaturalEngine.PHONON_CPU, ModelManifest.PHONON) { gate.naturalVoiceAllowed },
                SystemVoiceProvider(context),
            ),
            ledger,
        )
    }
}

/**
 * The debug menu's "natural voice crashes" (F05-AT07): while on, every call fails as a crash, as a
 * native one would. Release builds bind [DevOverrides.None], so it never fires there.
 */
private class CrashInjecting(
    private val real: EngineProvider,
    private val overrides: DevOverrides,
) : EngineProvider by real {
    override suspend fun create(): Synthesizer {
        val synth = real.create()
        return object : Synthesizer by synth {
            override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult =
                if (overrides.state.value.naturalVoiceCrashes) {
                    SynthResult.Failed(SynthFailure.CRASHED)
                } else {
                    synth.synthesize(text, renderBand, out)
                }
        }
    }
}

/** The bundled manifest (A4 §1) against what is in `noBackupFilesDir/models/` (A3). */
class InstalledModels(context: Context) {
    val entries: List<ModelEntry> =
        context.assets.open(ModelManifest.ASSET).use { ModelManifest.parse(it.reader().readText()) }
    private val store = ModelStore(File(context.noBackupFilesDir, "models"))

    /** `versionCode`, so an app update gives a stepped-down engine another chance (§11.4). */
    val appVersion: String = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toString()

    /** F05 Remove: the model's whole folder (its file and GPU cache). */
    fun remove(entry: ModelEntry) {
        store.fileOf(entry).parentFile?.deleteRecursively()
    }

    fun installed(id: String): InstalledModel? {
        val entry = entries.firstOrNull { it.id == id }
        val file = entry?.let(store::installed) ?: return null
        return InstalledModel(file, entry.sha256, store.cacheDir(entry))
    }
}

/**
 * Finds the voice to play with; with none at all, raises E-TTS-03 with Open settings (F05 "No
 * system TTS installed", F11). Called at first play (P4-08).
 */
class VoiceCheck @Inject constructor(
    private val registry: EngineRegistry,
    private val events: AppEvents,
    @ApplicationContext private val context: Context,
) {
    suspend fun engine(): EngineChoice = registry.best().also { if (it == EngineChoice.NoEngine) noVoice() }

    /** E-TTS-03: the phone has no voice; offers its text-to-speech settings. */
    fun noVoice() = events.send(
        AppEvent.Dialog(
            R.string.error_tts_03_title,
            R.string.error_tts_03,
            R.string.action_open_settings,
            dismiss = R.string.action_not_now,
            code = "E-TTS-03",
        ) { openTtsSettings() },
    )

    @Suppress("SwallowedException") // A phone with no TTS settings screen opens the general settings instead.
    private fun openTtsSettings() {
        val intent = Intent(TTS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val settings = Intent(android.provider.Settings.ACTION_SETTINGS)
            // Audit DS-26: a restricted profile may have no settings screen at all; then nothing opens.
            runCatching { context.startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    private companion object {
        const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
    }
}
