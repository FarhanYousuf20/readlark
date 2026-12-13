// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.voice.VoiceBenchmarks
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.segments.index.Wav
import com.publicshare.readlark.data.library.DocumentEntity
import java.io.File
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.SourceType
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.publicshare.readlark.models.ModelDownloader
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.ModelManifest
import javax.inject.Inject

/**
 * The debug demo menu (P1-08), a second launcher entry in debug builds only. Opens any screen by
 * its code. From a shell, with no drawer showing (for screenshots):
 *
 * `adb shell am start -n com.publicshare.readlark/.debug.menu.DebugMenuActivity \
 *   --es screen RD1-preparing --es theme dark --ef fontScale 2.0`
 */
@AndroidEntryPoint
class DebugMenuActivity : ComponentActivity() {
    @Inject lateinit var overrides: DebugDevOverrides
    @Inject lateinit var library: LibraryDao
    @Inject lateinit var storage: AppStorage
    @Inject lateinit var segments: SegmentIndex
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var downloads: ModelDownloader
    @Inject lateinit var benchmarks: VoiceBenchmarks

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (testHook()) return
        enableEdgeToEdge()
        val start = MenuLaunch(
            screen = intent.getStringExtra(EXTRA_SCREEN),
            theme = ThemeMode.from(intent.getStringExtra(EXTRA_THEME)),
            fontScale = intent.getFloatExtra(EXTRA_FONT_SCALE, 1f),
        )
        setContent { DebugMenu(overrides, start) }
    }

    /** e2e only: seed books, add cache, or switch page failures, then close. True if one ran. */
    private fun testHook(): Boolean {
        val seed = intent.getIntExtra(EXTRA_SEED_BOOKS, 0)
        val cacheFor = intent.getStringExtra(EXTRA_CACHE_DOC)
        when {
            seed > 0 -> seedBooks(seed)
            cacheFor != null -> addCache(cacheFor, intent.getIntExtra(EXTRA_CACHE_MB, 1))
            intent.hasExtra(EXTRA_FAIL_PAGES) -> { // F07-AT08: `--ez failPages true`
                overrides.update { it.copy(failPageRenders = intent.getBooleanExtra(EXTRA_FAIL_PAGES, false)) }
                finish()
            }
            intent.hasExtra(EXTRA_NO_BACKUP) -> { // F09-AT05: `--ez noBackup true`; applies at the next start
                val on = intent.getBooleanExtra(EXTRA_NO_BACKUP, false)
                lifecycleScope.launch {
                    settingsStore.update { it.copy(keepLibraryOutOfBackups = on) }
                    finish()
                }
            }
            intent.hasExtra(EXTRA_FIRST_RUN_DONE) -> { // e2e: tests of other screens start past ON1
                lifecycleScope.launch {
                    settingsStore.update { it.copy(firstRunDone = intent.getBooleanExtra(EXTRA_FIRST_RUN_DONE, true)) }
                    finish()
                }
            }
            intent.hasExtra(EXTRA_LISTENED_S) -> { // F10-AT05 on a device: `--el listenedS 36000`
                val seconds = intent.getLongExtra(EXTRA_LISTENED_S, 0)
                lifecycleScope.launch {
                    settingsStore.update { it.copy(listenedSecondsTotal = seconds) }
                    finish()
                }
            }
            GATE_EXTRAS.any(intent::hasExtra) -> { // F11-AT05, and Kokoro's GPU gate
                overrides.update {
                    it.copy(
                        force32Bit = intent.getBooleanExtra(EXTRA_FORCE_32BIT, it.force32Bit),
                        forceLowRam = intent.getBooleanExtra(EXTRA_FORCE_LOW_RAM, it.forceLowRam),
                        forceNoGpu = intent.getBooleanExtra(EXTRA_FORCE_NO_GPU, it.forceNoGpu),
                        // `--ei targetBucket 0`; -1 is the built-in value
                        kokoroTargetBucket = intent.getIntExtra(EXTRA_TARGET_BUCKET, it.kokoroTargetBucket ?: -1)
                            .takeIf { b -> b >= 0 },
                    )
                }
                finish()
            }
            voiceHook() -> Unit
            intent.hasExtra(EXTRA_THERMAL) -> { // F04-AT06: `--ei thermal 4` (CRITICAL); -1 is the phone's own
                val status = intent.getIntExtra(EXTRA_THERMAL, -1)
                overrides.update { it.copy(thermalStatus = status.takeIf { s -> s >= 0 }) }
                finish()
            }
            intent.hasExtra(EXTRA_TIMER_SKIP_MS) -> { // UF9: moves the sleep timer's clock on; 0 resets it
                val skip = intent.getLongExtra(EXTRA_TIMER_SKIP_MS, 0)
                overrides.update { it.copy(clockOffsetMillis = if (skip == 0L) 0 else it.clockOffsetMillis + skip) }
                finish()
            }
            else -> return false
        }
        return true
    }

    /**
     * e2e only: puts [count] books titled "E2E book 01"… in the Library, each with a stand-in
     * copy (they open the Reader placeholder), then closes. `--ei seedBooks 30`.
     */
    /** The natural voices' hooks (P5-01, P5-02); false when [intent] holds none. */
    private fun voiceHook(): Boolean {
        val mobile = intent.getBooleanExtra(EXTRA_DOWNLOAD_MOBILE, false)
        val model = intent.getStringExtra(EXTRA_DOWNLOAD_MODEL)
        when {
            // F05-AT03 to AT05, A5 AT-03: a test model from the device tests' local mirror
            intent.hasExtra(EXTRA_DOWNLOAD_URLS) -> downloads.start(testModel(intent), mobile)
            model != null -> { // a real model from its real mirrors (the host allow-list)
                val manifest = assets.open(ModelManifest.ASSET).use { ModelManifest.parse(it.reader().readText()) }
                downloads.start(manifest.first { it.id == model }, mobile)
            }
            intent.hasExtra(EXTRA_DOWNLOAD_CANCEL) -> downloads.cancel()
            intent.hasExtra(EXTRA_BENCHMARK) -> // F05-AT06, VO1 "Test again": `--es benchmark phonon`
                benchmarks.testAgain(requireNotNull(intent.getStringExtra(EXTRA_BENCHMARK)))
            intent.hasExtra(EXTRA_VOICE_MIRRORS) -> { // F11-AT06: `--es voiceMirrors <url>,…`; "" clears
                val urls = intent.getStringExtra(EXTRA_VOICE_MIRRORS).orEmpty().split(',').filter(String::isNotEmpty)
                overrides.update { it.copy(voiceMirrors = urls.takeIf(List<String>::isNotEmpty)) }
            }
            intent.hasExtra(EXTRA_VOICE_CRASHES) -> // F05-AT07: `--ez voiceCrashes true`
                overrides.update { it.copy(naturalVoiceCrashes = intent.getBooleanExtra(EXTRA_VOICE_CRASHES, false)) }
            else -> return false
        }
        finish()
        return true
    }

    /** A model that is not in the manifest, served by the e2e tests' local mirror: only its bytes matter. */
    private fun testModel(intent: android.content.Intent) = ModelEntry(
        id = "test-model",
        engine = "mediapipe",
        displayName = "Test model",
        fileName = "test-model.litertlm",
        bytes = intent.getLongExtra(EXTRA_DOWNLOAD_BYTES, 0),
        sha256 = requireNotNull(intent.getStringExtra(EXTRA_DOWNLOAD_SHA)),
        licence = "Apache-2.0",
        voices = emptyList(),
        minRamMb = 0,
        abis = emptyList(),
        mirrors = requireNotNull(intent.getStringExtra(EXTRA_DOWNLOAD_URLS)).split(','),
        playAssetPack = null,
    )

    private fun seedBooks(count: Int) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                repeat(count) { i ->
                    val n = (i + 1).toString().padStart(2, '0')
                    val at = SEED_EPOCH - i * SEED_STEP_MS
                    val book = DocumentEntity(
                        "e2e-$n", "E2E book $n", SourceType.PDF, SEED_PAGES, 1, FileState.PRESENT, null, at, at,
                    )
                    library.insert(book)
                    // A stand-in copy, so opening the book finds its file (F02 checks on open).
                    File(storage.libraryDir.apply { mkdirs() }, "e2e-$n.pdf").writeText("%PDF-1.4\n%%EOF\n")
                }
            }
            finish()
        }
    }

    /**
     * e2e only (F02-AT02): [megabytes] of listening cache for [docSha], as one real segment written
     * and committed through the segment store. `--es cacheDoc <docSha> --ei cacheMb 120`.
     */
    private fun addCache(docSha: String, megabytes: Int) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                segments.start()
                val key = SegmentKey("e2e-cache-$docSha".take(KEY_CHARS))
                val tmp = segments.tempFile(key, docSha)
                val pcm = megabytes * MEGABYTE - Wav.HEADER_BYTES
                tmp.outputStream().buffered().use { out ->
                    out.write(Wav.header(pcm))
                    val chunk = ByteArray(MEGABYTE)
                    var left = pcm
                    while (left > 0) {
                        val n = minOf(left, chunk.size)
                        out.write(chunk, 0, n)
                        left -= n
                    }
                }
                segments.commit(tmp, key, SegmentMeta(docSha, Wav.durationUs(pcm.toLong()), 0))
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_SEED_BOOKS = "seedBooks"
        const val EXTRA_CACHE_DOC = "cacheDoc"
        const val EXTRA_CACHE_MB = "cacheMb"
        const val EXTRA_FAIL_PAGES = "failPages"
        const val EXTRA_TIMER_SKIP_MS = "timerSkipMs"
        const val EXTRA_THERMAL = "thermal"
        const val EXTRA_VOICE_CRASHES = "voiceCrashes"
        const val EXTRA_VOICE_MIRRORS = "voiceMirrors"
        const val EXTRA_DOWNLOAD_URLS = "downloadUrls"
        const val EXTRA_DOWNLOAD_BYTES = "downloadBytes"
        const val EXTRA_DOWNLOAD_SHA = "downloadSha"
        const val EXTRA_DOWNLOAD_MOBILE = "downloadMobile"
        const val EXTRA_DOWNLOAD_CANCEL = "downloadCancel"
        const val EXTRA_BENCHMARK = "benchmark"
        const val EXTRA_DOWNLOAD_MODEL = "downloadModel"
        const val EXTRA_NO_BACKUP = "noBackup"
        const val EXTRA_LISTENED_S = "listenedS"
        const val EXTRA_FIRST_RUN_DONE = "firstRunDone"
        const val EXTRA_FORCE_32BIT = "force32Bit"
        const val EXTRA_FORCE_LOW_RAM = "forceLowRam"
        const val EXTRA_FORCE_NO_GPU = "forceNoGpu"
        const val EXTRA_TARGET_BUCKET = "targetBucket"
        private val GATE_EXTRAS =
            listOf(EXTRA_FORCE_32BIT, EXTRA_FORCE_LOW_RAM, EXTRA_FORCE_NO_GPU, EXTRA_TARGET_BUCKET)
        private const val MEGABYTE = 1024 * 1024
        private const val KEY_CHARS = 64
        private const val SEED_PAGES = 12
        private const val SEED_EPOCH = 1_764_800_000_000L
        private const val SEED_STEP_MS = 60_000L
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_THEME = "theme"
        const val EXTRA_FONT_SCALE = "fontScale"
    }
}

data class MenuLaunch(val screen: String? = null, val theme: ThemeMode = ThemeMode.System, val fontScale: Float = 1f)

enum class ThemeMode {
    System,
    Light,
    Dark,
    ;

    companion object {
        fun from(value: String?): ThemeMode = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: System
    }
}
