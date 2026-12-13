// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import com.publicshare.readlark.ui.screens.settings.DiagnosticsViewModel
import com.publicshare.readlark.models.DownloadState
import com.publicshare.readlark.models.ModelDownloader
import com.publicshare.readlark.voice.VoiceBenchmarks
import com.publicshare.readlark.voice.VoiceReadyNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.runBlocking
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.data.AppStorage
import android.app.Application
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.playback.ErrorGuard
import androidx.work.Configuration
import com.publicshare.readlark.data.extract.ReadlarkWorkerFactory
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Hilt's root (A1 ADR 04). In v1.1 the :synth process gets a minimal graph here (ARCHITECTURE §3).
 * Android also creates this class in androidx.pdf's isolated PDF process, which may not touch
 * files: nothing here is built until it is asked for, and `onCreate` works only in the main process.
 */
@HiltAndroidApp
class ReadlarkApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: dagger.Lazy<ReadlarkWorkerFactory>
    @Inject lateinit var storage: dagger.Lazy<AppStorage>
    @Inject lateinit var settings: dagger.Lazy<SettingsStore>
    @Inject lateinit var downloads: dagger.Lazy<ModelDownloader>
    @Inject lateinit var benchmarks: dagger.Lazy<VoiceBenchmarks>
    @Inject lateinit var voiceReady: dagger.Lazy<VoiceReadyNotice>
    @Inject lateinit var diagnostics: dagger.Lazy<DiagnosticsLog>

    /** Start-up work that throws is logged (area and class only), never fatal (crash and ANR audit). */
    private val guard by lazy {
        ErrorGuard.handler("app_start") { event, area, error ->
            diagnostics.get().log(event, "area" to area, "error" to error)
        }
    }

    override fun onCreate() {
        NoUrlConnections.install() // AT-06: first, before any library can make a request; every process
        super.onCreate()
        // F09: the library moves in or out of backups here, before Room opens it and before the
        // playback service can start; only in the main process (the PDF ones may not touch files).
        if (getProcessName() == packageName) {
            val started = System.currentTimeMillis()
            // A settings file that cannot be read (beyond DataStore's corruption handler) must not stop the
            // app from starting: the library stays where it is (crash and ANR audit, 9 Dec 2026).
            val keepOut = runCatching { runBlocking { settings.get().current().keepLibraryOutOfBackups } }
                .getOrElse { storage.get().libraryOutOfBackupsNow() }
            storage.get().settleLibrary(keepOut)
            // P6-01c: nothing below is needed for the first screen, and each touches files, so it runs
            // off the main thread once the library has settled.
            CoroutineScope(SupervisorJob() + Dispatchers.Default + guard).launch {
                File(cacheDir, DiagnosticsViewModel.SHARE_DIR).deleteRecursively() // F10: last share's file goes
                // An import or paste cut off by the process ending leaves its temp file (up to 500 MB): it
                // goes, unless written since this start (an import running now) (audit DS-17).
                storage.get().libraryDir.listFiles { f ->
                    (f.name.startsWith(".import-") || f.name.startsWith(".paste-")) && f.name.endsWith(".tmp") &&
                        f.lastModified() < started
                }?.forEach { it.delete() }
                downloads.get().resume() // F05-AT03: a voice download that outlived the process goes on
                // F05: a voice installed now, or updated with the app or its model, is measured (VO3).
                benchmarks.get().watch(downloads.get().state.filter { it is DownloadState.Installed })
                voiceReady.get().watch(CoroutineScope(SupervisorJob() + Dispatchers.Main + guard)) // F11 step 8
            }
        }
    }

    /** WorkManager starts on first use with our factory; its default start-up provider is removed in the manifest. */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory.get()).build()
}

/** The error guard for an app scope in [area], reporting to this log (crash and ANR audit, 9 Dec 2026). */
fun DiagnosticsLog.guard(area: String): kotlinx.coroutines.CoroutineExceptionHandler =
    ErrorGuard.handler(area) { event, a, error -> log(event, "area" to a, "error" to error) }
