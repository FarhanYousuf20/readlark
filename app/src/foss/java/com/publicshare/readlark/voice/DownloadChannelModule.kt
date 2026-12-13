// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.StatFs
import com.publicshare.readlark.R
import com.publicshare.readlark.models.DownloadManagerTransfer
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.ModelSources
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** `foss` (GitHub, F-Droid): DownloadManager from the manifest's mirrors, in order (ARCHITECTURE §14). */
@Module
@InstallIn(SingletonComponent::class)
object DownloadChannelModule {
    @Provides
    fun channel(@ApplicationContext context: Context): DownloadChannel {
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val transfer = DownloadManagerTransfer(
            context,
            context.getString(R.string.voice_download_title),
            allowLoopbackHttp = debuggable, // the device tests' local mirror (A5 AT-03); never in release
        )
        return DownloadChannel(transfer, ModelSources(ModelEntry::mirrors)) { freeBytes(context) }
    }

    /** The download lands outside, then is copied in: both places must have room (A4 §2). */
    private fun freeBytes(context: Context): Long {
        // Audit DS-26: a folder that cannot be read (storage unmounted) has no room, never a crash.
        fun free(dir: java.io.File?) = dir?.let { runCatching { StatFs(it.path).availableBytes }.getOrNull() } ?: 0L
        return minOf(free(context.noBackupFilesDir), free(context.getExternalFilesDir(null)))
    }
}
