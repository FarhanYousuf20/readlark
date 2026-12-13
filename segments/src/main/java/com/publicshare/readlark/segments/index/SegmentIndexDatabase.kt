// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import java.io.File

/**
 * `segindex.db` (A3): the segment index, installed models and engine capabilities. A cache in
 * `noBackupFilesDir`, never backed up (I9); a schema change may drop and rebuild it, because the
 * audio is regenerated. `SegmentIndex` (P4-06) is the only code that deletes segment files.
 */
@Database(
    entities = [SegmentEntity::class, InstalledModelEntity::class, EngineCapabilityEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SegmentIndexDatabase : RoomDatabase() {
    abstract fun segments(): SegmentDao

    abstract fun models(): InstalledModelDao

    abstract fun capabilities(): EngineCapabilityDao

    companion object {
        const val FILE_NAME = "segindex.db"

        /** Where the index lives: `noBackupFilesDir/segindex.db` (ARCHITECTURE §8.1). */
        fun file(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)

        fun open(context: Context): SegmentIndexDatabase =
            Room.databaseBuilder(context, SegmentIndexDatabase::class.java, file(context).absolutePath)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

@Dao
interface SegmentDao {
    @Upsert
    suspend fun upsert(segment: SegmentEntity)

    @Query("SELECT * FROM segment WHERE segmentKey = :key")
    suspend fun get(key: String): SegmentEntity?

    @Query("SELECT * FROM segment WHERE docSha = :docSha")
    suspend fun forDocument(docSha: String): List<SegmentEntity>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM segment WHERE state = 'READY'")
    suspend fun readyBytes(): Long

    @Query("DELETE FROM segment WHERE segmentKey = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM segment WHERE docSha = :docSha")
    suspend fun deleteDocument(docSha: String)

    // Blocking forms for SegmentIndex, which runs on the writer's and the IO threads, never main.
    @Query("SELECT * FROM segment")
    fun allBlocking(): List<SegmentEntity>

    @Upsert
    fun upsertBlocking(segment: SegmentEntity)

    @Query("DELETE FROM segment WHERE segmentKey IN (:keys)")
    fun deleteBlocking(keys: List<String>)

    @Query("UPDATE segment SET lastAccessAt = :at WHERE segmentKey = :key")
    fun touchBlocking(key: String, at: Long)
}

@Dao
interface InstalledModelDao {
    @Upsert
    suspend fun upsert(model: InstalledModelEntity)

    @Query("SELECT * FROM installed_model")
    suspend fun all(): List<InstalledModelEntity>

    @Query("DELETE FROM installed_model WHERE sha256 = :sha256")
    suspend fun delete(sha256: String)
}

@Dao
interface EngineCapabilityDao {
    @Upsert
    suspend fun upsert(capability: EngineCapabilityEntity)

    @Query("SELECT * FROM engine_capability WHERE engineId = :engineId AND modelFingerprint = :fingerprint")
    suspend fun forEngine(engineId: String, fingerprint: String): List<EngineCapabilityEntity>

    /** The newest rate for [engineId] at [bandTenths], whatever its fingerprint (the phone's voice, unstarted). */
    @Query(
        "SELECT * FROM engine_capability WHERE engineId = :engineId AND renderBandTenths = :bandTenths " +
            "ORDER BY measuredAt DESC LIMIT 1",
    )
    suspend fun latest(engineId: String, bandTenths: Int): EngineCapabilityEntity?

    @Query("DELETE FROM engine_capability WHERE engineId = :engineId")
    suspend fun deleteEngine(engineId: String)
}
