// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.content.Context
import android.os.StatFs
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.publicshare.readlark.models.ModelManifest
import com.publicshare.readlark.models.ModelSources
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/**
 * `play`: each model's on-demand Play asset pack (ARCHITECTURE §14, A4 §2 "Play flavor"). Play keeps
 * the pack in the app's internal storage and the install copies it beside, so internal space counts.
 * Linked under the GPL section 7 permission in LICENSE-EXCEPTION.md.
 */
@Module
@InstallIn(SingletonComponent::class)
object DownloadChannelModule {
    @Provides
    fun channel(@ApplicationContext context: Context): DownloadChannel {
        val manifest = context.assets.open(ModelManifest.ASSET).use { ModelManifest.parse(it.reader().readText()) }
        val transfer = AssetPackTransfer(AssetPackManagerFactory.getInstance(context), manifest)
        return DownloadChannel(transfer, ModelSources(AssetPackTransfer::sourcesOf)) {
            StatFs(context.noBackupFilesDir.path).availableBytes
        }
    }
}
