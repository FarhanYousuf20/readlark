// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import com.publicshare.readlark.guard
import android.app.ActivityManager
import android.content.Context
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.models.JobStore
import com.publicshare.readlark.models.ModelDownloader
import com.publicshare.readlark.models.ModelInstaller
import com.publicshare.readlark.models.ModelSource
import com.publicshare.readlark.models.ModelSources
import com.publicshare.readlark.models.ModelStore
import com.publicshare.readlark.models.Transfer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton

/**
 * How a flavor fetches models (ARCHITECTURE §14): its [Transfer], where each model comes from, and
 * the free space that counts. `foss`: DownloadManager from the mirrors; `play`: Play Asset Delivery.
 * Each flavor's `DownloadChannelModule` provides it.
 */
class DownloadChannel(val transfer: Transfer, val sources: ModelSources, val freeBytes: () -> Long)

/**
 * The voice download (ARCHITECTURE §14, A4 §2): one contract for both flavors, the space check,
 * retries, stall rule and verified install, over the flavor's [DownloadChannel]. One job at a
 * time, saved in `noBackupFilesDir/models/` beside the models it installs (A3).
 */
@Module
@InstallIn(SingletonComponent::class)
object ModelDownloadModule {
    @Provides
    @Singleton
    fun modelDownloader(
        @ApplicationContext context: Context,
        channel: DownloadChannel,
        log: DiagnosticsLog,
    ): ModelDownloader {
        val models = File(context.noBackupFilesDir, MODELS)
        return ModelDownloader(
            transfer = channel.transfer,
            installer = ModelInstaller(models),
            jobs = JobStore(File(models, JOB)),
            store = ModelStore(models),
            freeBytes = channel.freeBytes,
            now = System::currentTimeMillis,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + log.guard("downloads")),
            sources = channel.sources,
            log = { voice, bytes, result, ms, mirror ->
                log.log(
                    "model_download",
                    "voice" to voice, "bytes" to bytes, "result" to result, "ms" to ms, "mirror_index" to mirror,
                )
            },
            canPoll = ::active,
        )
    }

    @Provides
    fun modelSource(downloader: ModelDownloader): ModelSource = downloader

    /** Visible, or playing in the foreground service: never a cached process (see ModelDownloader.canPoll). */
    private fun active(): Boolean {
        val me = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(me)
        return me.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
    }

    private const val MODELS = "models"
    private const val JOB = "download.json"
}
