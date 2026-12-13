// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.library

import com.publicshare.readlark.data.settings.ReadingMode
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** The library list and its documents (F02). */
@Dao
interface LibraryDao {
    /** Adds a document; the same docSha imported again keeps the first row and its position (F01). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(document: DocumentEntity): Long

    @Upsert
    suspend fun upsert(document: DocumentEntity)

    /** Last read first (F02). */
    @Transaction
    @Query("SELECT * FROM document ORDER BY lastOpenedAt DESC")
    fun observeLibrary(): Flow<List<DocumentWithPosition>>

    @Query("SELECT * FROM document WHERE docSha = :docSha")
    suspend fun get(docSha: String): DocumentEntity?

    @Transaction
    @Query("SELECT * FROM document WHERE docSha = :docSha")
    suspend fun withPosition(docSha: String): DocumentWithPosition?

    @Query("UPDATE document SET lastOpenedAt = :at WHERE docSha = :docSha")
    suspend fun markOpened(docSha: String, at: Long)

    /** F02 Rename (1 to 120 characters, checked by the caller). */
    @Query("UPDATE document SET title = :title WHERE docSha = :docSha")
    suspend fun rename(docSha: String, title: String)


    @Query("UPDATE document SET fileState = :state WHERE docSha = :docSha")
    suspend fun setFileState(docSha: String, state: FileState)

    /** Removes the row; its position goes with it (cascade). Files are removed by the caller (F02). */
    @Query("DELETE FROM document WHERE docSha = :docSha")
    suspend fun delete(docSha: String)
}

/** Reading positions (F03): one per document, written on every save point. */
@Dao
interface PositionDao {
    @Upsert
    suspend fun save(position: ReadingPositionEntity)

    @Query("SELECT * FROM reading_position WHERE docSha = :docSha")
    suspend fun get(docSha: String): ReadingPositionEntity?

    /** The book listened to most recently (media resumption, ARCHITECTURE §9). */
    @Query("SELECT docSha FROM reading_position ORDER BY updatedAt DESC LIMIT 1")
    suspend fun lastListened(): String?

    @Query("SELECT * FROM reading_position WHERE docSha = :docSha")
    fun observe(docSha: String): Flow<ReadingPositionEntity?>
}

/** What each book remembers of how it is read (A3 v2 and v3): its speed (F04) and its view (F07). */
@Dao
interface BookPrefsDao {
    /** F04: remember this book's speed; null returns it to the app default. */
    @Query("UPDATE document SET speedTenths = :tenths WHERE docSha = :docSha")
    suspend fun setSpeed(docSha: String, tenths: Int?)

    /** F07: remember this book's view; null returns it to the app setting. */
    @Query("UPDATE document SET readingMode = :mode WHERE docSha = :docSha")
    suspend fun setReadingMode(docSha: String, mode: ReadingMode?)
}
