// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import kotlinx.coroutines.withContext
import com.publicshare.readlark.guard
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.publicshare.readlark.dev.DevOverrides
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.ui.components.PlayButtonState
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** The benchmark ([VoiceBenchmarks]) with this phone's heat, the player and the screen as its holds. */
@Suppress("MatchingDeclarationName") // the module and the holds it uses
@Module
@InstallIn(SingletonComponent::class)
object BenchmarkModule {
    @Provides
    @Singleton
    // The log's values are a vararg, one small array per run; a Hilt provider takes one parameter per
    // collaborator it wires.
    @Suppress("SpreadOperator", "LongParameterList")
    fun voiceBenchmarks(
        @ApplicationContext context: Context,
        registry: EngineRegistry,
        capabilities: CapabilityStore,
        holds: BenchmarkHolds,
        diagnostics: DiagnosticsLog,
        kokoroGpu: KokoroGpuFailure,
    ): VoiceBenchmarks {
        val ramMb = ActivityManager.MemoryInfo().also {
            context.getSystemService(ActivityManager::class.java).getMemoryInfo(it)
        }.totalMem / BYTES_PER_MB
        return VoiceBenchmarks(
            registry = registry,
            store = capabilities,
            marks = BenchmarkMarks(File(context.noBackupFilesDir, MARKS)),
            hold = holds::now,
            clockMs = SystemClock::elapsedRealtime,
            scratch = File(context.cacheDir, SCRATCH),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + diagnostics.guard("benchmark")),
            startFailed = kokoroGpu::onStartFailed,
            beforeRun = holds::releaseNaturalVoice,
            log = { line ->
                val rates = line.rates.orEmpty().map { (band, r) -> "r_$band" to r }
                diagnostics.log(
                    "benchmark_result",
                    "voice" to line.voice, "engine" to line.engine,
                    "result" to when {
                        line.rates == null -> "failed"
                        line.rates.isEmpty() -> "no_time" // started, but no whole sentence in its share
                        else -> "measured"
                    },
                    *rates.toTypedArray(),
                    "ms" to line.ms, "speak_ms" to line.speakMs, "ram_mb" to ramMb, "device_model" to deviceModel(),
                )
            },
        )
    }

    /** `Build.MODEL` as a log token (the phone, never the listener: A6 allows it in diagnostics). */
    private fun deviceModel(): String = Build.MODEL.lowercase(Locale.ROOT)
        .map { if (it.isLetterOrDigit()) it else '_' }.joinToString("").take(MODEL_CHARS)

    private const val BYTES_PER_MB = 1024L * 1024
    private const val MODEL_CHARS = 40
    private const val MARKS = "engines/benchmarked"
    private const val SCRATCH = "benchmark"
}

/** What holds the benchmark back now: heat first, then a natural voice reading, then the app off screen. */
class BenchmarkHolds @Inject constructor(
    @ApplicationContext private val context: Context,
    private val player: PlayerConnection,
    private val overrides: DevOverrides,
) {
    /**
     * The test borrows the engine (owner, 9 Dec 2026): a paused book that holds a natural voice (about
     * 300 MB) is unloaded before the test starts its own, its place saved; Play loads it again, with
     * "Preparing audio" while the voice starts. Two engines at once got the app killed at 862 MB.
     */
    suspend fun releaseNaturalVoice() {
        val now = player.state.value ?: return
        if (Voice.ofEngine(now.voice) == Voice.SYSTEM) return
        withContext(Dispatchers.Main) { runCatching { player.unload() } }
    }

    fun now(): BenchmarkHold? {
        val pm = context.getSystemService(PowerManager::class.java)
        val thermal = overrides.state.value.thermalStatus
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pm.currentThermalStatus else 0
        val now = player.state.value
        val playState = now?.playState
        // Only a natural voice reading holds it (owner, 7 Dec 2026): the phone's voice runs in its own app.
        val natural = now != null && Voice.ofEngine(now.voice) != Voice.SYSTEM
        val me = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        return when {
            thermal >= PowerManager.THERMAL_STATUS_SEVERE -> BenchmarkHold.HOT
            natural && (playState == PlayButtonState.Pause || playState == PlayButtonState.Preparing) ->
                BenchmarkHold.PLAYING
            me.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> BenchmarkHold.AWAY
            else -> null
        }
    }
}
