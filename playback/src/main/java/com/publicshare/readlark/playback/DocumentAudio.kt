// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.content.Context
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.segments.index.SegmentIndexDatabase
import com.publicshare.readlark.segments.index.StorageManagerSpace
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A document's cached audio, as the rest of the app sees it (F02): its size, and removing it all.
 * Playback owns the segment cache and its pins, so removal goes through here; P4-08 adds stopping
 * playback and releasing pins before [remove] deletes anything.
 */
@Singleton
class DocumentAudio @Inject constructor(private val index: SegmentIndex) {
    /** Bytes of listening cache for [docSha]. */
    suspend fun cacheBytes(docSha: String): Long = index.bytesFor(docSha)

    /** Bytes of listening cache for every book (ST1, ST2). */
    suspend fun totalBytes(): Long = withContext(Dispatchers.IO) {
        index.start()
        index.cacheBytes()
    }

    /**
     * F09 "Clear listening cache": every unpinned segment; the playing book's next 90 s and last 60 s
     * are pinned (§8.4) and stay, so playback never notices (I3, F09-AT04). Returns the bytes freed.
     */
    suspend fun clear(): Long = withContext(Dispatchers.IO) {
        index.start()
        index.clearUnpinned()
    }

    /** Deletes every segment of [docSha]; safe to repeat. Returns the bytes freed. */
    suspend fun remove(docSha: String): Long = index.removeDocument(docSha)
}

@Module
@InstallIn(SingletonComponent::class)
internal object SegmentsModule {
    /** `noBackupFilesDir/segindex.db` and `noBackupFilesDir/segments/` (ARCHITECTURE §8.1). */
    @Provides
    @Singleton
    fun segmentIndex(@ApplicationContext context: Context): SegmentIndex {
        val root = File(context.noBackupFilesDir, SEGMENTS_DIR)
        return SegmentIndex(SegmentIndexDatabase.open(context), root, StorageManagerSpace(context, root))
    }

    /** Measured voice speeds (A3 EngineCapability), for the speed tiers (§11.3). */
    @Provides
    @Singleton
    fun capabilities(@ApplicationContext context: Context, index: SegmentIndex): CapabilityStore =
        index.capabilities(context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode)

    private const val SEGMENTS_DIR = "segments"
}
