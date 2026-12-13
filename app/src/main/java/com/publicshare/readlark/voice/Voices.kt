// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import kotlinx.coroutines.Dispatchers
import com.publicshare.readlark.dev.DevOverrides
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.ModelManifest
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.tts.api.CrashLedger
import com.publicshare.readlark.tts.api.DefaultVoice
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.tts.system.SystemVoiceProvider
import com.publicshare.readlark.ui.screens.voices.VoiceAvailability
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceOption
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** The voice that reads now (the listener's choice, else the one the ladder picks), as it changes. */
fun interface VoiceNow {
    fun kind(): kotlinx.coroutines.flow.Flow<VoiceKind>
}

/** F05's three voices: the id the default voice setting holds ([EngineProvider.voice]) and the model each needs. */
enum class Voice(val id: String, val model: String?, val kind: VoiceKind) {
    KOKORO("kokoro", ModelManifest.KOKORO, VoiceKind.Natural),
    PHONON("phonon", ModelManifest.PHONON, VoiceKind.NaturalLighter),
    SYSTEM(SystemVoiceProvider.VOICE, null, VoiceKind.Phone),
    ;

    companion object {
        fun of(kind: VoiceKind): Voice = entries.first { it.kind == kind }

        fun ofId(id: String?): Voice? = entries.firstOrNull { it.id == id }

        fun ofModel(modelId: String?): Voice? = entries.firstOrNull { it.model != null && it.model == modelId }

        /** The voice an engine reads with (`kokoro-gpu` is Kokoro, §11.5). */
        fun ofEngine(engineId: String): Voice = entries.firstOrNull {
            it.model != null && engineId.startsWith(it.id + "-")
        } ?: SYSTEM
    }
}

/** A download size in whole MB as the manifest and the store state it (decimal). */
fun ModelEntry.sizeMb(): Int = (bytes / BYTES_PER_MB).roundToInt()

private const val BYTES_PER_MB = 1_000_000.0

/**
 * What VO1, ST2, ON2 and the Reader know about the voices on this phone (F05): which are installed or
 * possible (§11.2 gate), their sizes, what the benchmark measured (§11.3), which one is the default,
 * and a voice stepped down for crashes (§11.4).
 */
@Suppress(
    "TooManyFunctions", // one small question per screen that asks it; splitting would scatter F05's rules
    "LongParameterList", // each source F05 reads, plus the debug-only mirror override (None in release)
)
class VoiceCatalog @Inject constructor(
    private val gate: DeviceGate,
    private val models: InstalledModels,
    /** The ladder; F05 Remove withholds voices on it while the book switches away. */
    val registry: EngineRegistry,
    private val capabilities: CapabilityStore,
    private val ledger: CrashLedger,
    private val settings: SettingsStore,
    private val overrides: DevOverrides,
) {
    /** [voice]'s manifest entry; a debug build's e2e mirror replaces its hosts (release: never). */
    fun entry(voice: Voice): ModelEntry? {
        val entry = models.entries.firstOrNull { it.id == voice.model }
        val mirrors = overrides.state.value.voiceMirrors ?: return entry
        return entry?.copy(mirrors = mirrors)
    }

    fun installed(voice: Voice): Boolean = voice.model == null || models.installed(voice.model) != null

    /** The natural voices installed, for ST2 and Remove. */
    fun installedNatural(): List<Voice> = Voice.entries.filter { it.model != null && installed(it) }

    /** Bytes the installed natural voices' model files hold (ST2). */
    fun installedBytes(): Long = installedNatural().mapNotNull(::entry).sumOf { it.bytes }

    /** F09: voice downloads may use mobile data. */
    suspend fun mobileDataAllowed(): Boolean = !settings.current().downloadsWifiOnly

    /** VO1's cards in order, and the voice playback would use now. */
    suspend fun options(): Pair<List<VoiceOption>, VoiceKind> {
        val options = Voice.entries.map { voice ->
            val entry = entry(voice)
            val availability = when {
                voice == Voice.SYSTEM -> VoiceAvailability.Installed
                !gate.allows(voice) -> VoiceAvailability.Unsupported // E-DL-05; Kokoro also needs the GPU
                !installed(voice) -> VoiceAvailability.NotInstalled
                rungs(voice).isNotEmpty() && rungs(voice).all(registry::steppedDown) -> VoiceAvailability.Failed
                else -> VoiceAvailability.Installed
            }
            val tier = if (availability == VoiceAvailability.Installed) tierOf(rate(voice)) else null
            VoiceOption(voice.kind, availability, entry?.sizeMb(), tier)
        }
        return options to selected().kind
    }

    /** The listener's choice, else the voice [DefaultVoice] picks now (F05 "default marked"). */
    suspend fun selected(): Voice {
        val chosen = Voice.ofId(settings.current().defaultVoiceId)?.takeIf(::installed)
        if (chosen != null) return chosen
        val accept = DefaultVoice.accepting(null, registry.providers) { rateOf(it) }
        val ready = registry.providers.filter { it.isAvailable() && !registry.steppedDown(it) }
        val pick = ready.dropLast(1).firstOrNull { accept(it) } ?: ready.lastOrNull()
        return pick?.let { Voice.ofEngine(it.engineId.value) } ?: Voice.SYSTEM
    }

    /** The rate of [voice]'s first usable rung at band 1.0 (§11.3); null until measured. */
    suspend fun rate(voice: Voice): Double? =
        rungs(voice).firstOrNull { !registry.steppedDown(it) }?.let { rateOf(it) }

    /** The live limit ON2 shows, in x; null before a benchmark (F11 "Speed tested after download"). */
    suspend fun liveLimit(voice: Voice): Float? = rate(voice)?.let(Tiers::liveLimitTenths)?.let { it / TENTHS }

    /** Try again (VO1 "Paused after a problem"): the voice's rungs are back on the ladder. */
    fun reset(voice: Voice) = rungs(voice).forEach { ledger.reset(it.engineId) }

    fun rungs(voice: Voice): List<EngineProvider> = registry.providers.filter { it.voice == voice.id }

    private suspend fun rateOf(provider: EngineProvider): Double? {
        val band = DefaultVoice.AT_TENTHS
        return provider.fingerprint?.let { capabilities.rCool(provider.engineId.value, it, band) }
            ?: capabilities.latest(provider.engineId.value, band)
    }

    private companion object {
        const val TENTHS = 10f
    }
}

/** I8's verdict as VO1 tags: any speed, live up to a limit, or prepared ahead only; null until measured. */
fun tierOf(rate: Double?): VoiceTier? {
    val limit = rate?.let(Tiers::liveLimitTenths)
    return when {
        rate == null -> null
        limit == null -> VoiceTier.AheadOnly
        limit >= Tiers.MAX_TENTHS -> VoiceTier.AnySpeed
        else -> VoiceTier.LiveUpTo(limit / TENTHS_F)
    }
}

private const val TENTHS_F = 10f

/** The listener chose a voice (VO1, VO3 Make default, F11 Switch): it is the default and takes over now. */
class VoiceChoice @Inject constructor(
    private val settings: SettingsStore,
    private val player: PlayerConnection,
) {
    suspend fun choose(voice: Voice) {
        settings.update { it.copy(defaultVoiceId = voice.id) }
        // Only a loaded book has a voice to change; no book, no connection (and no service started).
        if (player.state.value != null) player.switchVoice(voice.id)
    }

    /** VO3 Keep current: [voice], already reading, becomes the listener's choice; nothing switches. */
    suspend fun keep(voice: Voice) {
        settings.update { it.copy(defaultVoiceId = voice.id) }
    }
}

/**
 * F05 Remove (ST2, after F09's dialog): the natural voices' model folders, their measured rates and
 * their audio go; a book reading with one goes on in the next voice from the next sentence
 * (F05-AT09). As F09 orders it: the ladder withholds the voices, the book switches at a sentence
 * boundary (I7) while the old voice can still make what it owes, then the files and the audio go.
 * Leaving the screen does not stop it halfway.
 */
@Singleton
class VoiceRemoval @Inject constructor(
    val catalog: VoiceCatalog,
    private val models: InstalledModels,
    private val segments: SegmentIndex,
    private val settings: SettingsStore,
    private val player: PlayerConnection,
    private val benchmarks: VoiceBenchmarks,
) {
    /** Removes every installed natural voice; returns the bytes the model files held. */
    suspend fun removeNatural(): Long = withContext(NonCancellable) {
        val voices = catalog.installedNatural()
        if (voices.isEmpty()) return@withContext 0L
        remove(voices)
    }

    private suspend fun remove(voices: List<Voice>): Long {
        val ids = voices.map { it.id }.toSet()
        val registry = catalog.registry
        registry.withheld += ids
        benchmarks.stopFor(ids) // audit DS-11: no voice test runs on files about to go
        try {
            settings.update { if (it.defaultVoiceId in ids) it.copy(defaultVoiceId = null) else it }
            if (player.state.value != null) player.switchVoice()
            // Deleting a 295 MB model and its audio is slow file work: off the main thread.
            return withContext(Dispatchers.IO) {
                var bytes = 0L
                voices.forEach { voice ->
                    val entry = catalog.entry(voice) ?: return@forEach
                    bytes += entry.bytes
                    models.remove(entry)
                    benchmarks.forget(voice.id)
                }
                segments.removeVoices(voices.flatMap(catalog::rungs).map { it.engineId.value }.toSet())
                bytes
            }
        } finally {
            registry.withheld -= ids
        }
    }
}
