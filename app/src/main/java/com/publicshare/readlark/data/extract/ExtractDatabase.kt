// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A3 `ExtractedPage.status`. */
enum class PageStatus { OK, SCANNED, FAILED }

/** A3 `SpeechUnit.pauseAfter`. */
enum class PauseAfter { SENTENCE, PARAGRAPH }

/** A3 `Chapter.source`: from the PDF outline, or page ranges when there is none. */
enum class ChapterSource { OUTLINE, PAGES }

/** One extracted page (A3), keyed by document, pipeline version and page. */
@Entity(tableName = "extracted_page", primaryKeys = ["docSha", "pipelineVersion", "page"])
data class ExtractedPageEntity(
    val docSha: String,
    val pipelineVersion: Int,
    val page: Int,
    val status: PageStatus,
    val text: String,
    val lineGeometry: ByteArray?,
) {
    override fun equals(other: Any?): Boolean = other is ExtractedPageEntity &&
        docSha == other.docSha && pipelineVersion == other.pipelineVersion && page == other.page &&
        status == other.status && text == other.text && lineGeometry.contentEquals(other.lineGeometry)

    override fun hashCode(): Int = arrayOf<Any>(docSha, pipelineVersion, page, status, text).contentHashCode() * HASH +
        (lineGeometry?.contentHashCode() ?: 0)
}

/** One speech unit, usually a sentence (A3). [anchorsJson] holds page, charStart, charEnd per part. */
@Entity(tableName = "speech_unit", primaryKeys = ["docSha", "pipelineVersion", "unitIndex"])
data class SpeechUnitEntity(
    val docSha: String,
    val pipelineVersion: Int,
    val unitIndex: Int,
    val text: String,
    val anchorsJson: String,
    val paragraphId: Int,
    val chapterIndex: Int,
    val pauseAfter: PauseAfter,
    val estPhonemes: Int,
)

/** One chapter (A3): its title and the first and last unit. */
@Entity(tableName = "chapter", primaryKeys = ["docSha", "pipelineVersion", "chapterIndex"])
data class ChapterEntity(
    val docSha: String,
    val pipelineVersion: Int,
    val chapterIndex: Int,
    val title: String,
    val firstUnit: Int,
    val lastUnit: Int,
    val source: ChapterSource,
)

/**
 * `extract.db` (A3): the extraction cache, in `noBackupFilesDir`, never backed up. A schema change
 * may drop it (destructive migration); a `pipelineVersion` bump invalidates rows, not the schema.
 */
@Database(
    entities = [ExtractedPageEntity::class, SpeechUnitEntity::class, ChapterEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ExtractDatabase : RoomDatabase() {
    abstract fun extract(): ExtractDao

    abstract fun pages(): PageDao
}

/** Extracted pages (F01, §4.3). */
@Dao
interface PageDao {
    @Upsert
    suspend fun savePages(pages: List<ExtractedPageEntity>)

    @Query("SELECT * FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version ORDER BY page")
    suspend fun pages(docSha: String, version: Int): List<ExtractedPageEntity>

    @Query(
        "SELECT * FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version " +
            "AND page BETWEEN :from AND :to ORDER BY page",
    )
    suspend fun pageRange(docSha: String, version: Int, from: Int, to: Int): List<ExtractedPageEntity>

    /** Which pages are already extracted: the resume point after process death (F01-AT08). */
    @Query("SELECT page FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version")
    suspend fun extractedPages(docSha: String, version: Int): List<Int>

    /** The book's scanned pages so far (F07: the page view's scan banner). */
    @Query(
        "SELECT page FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version AND status = 'SCANNED'",
    )
    fun observeScannedPages(docSha: String, version: Int): Flow<List<Int>>

    @Query("SELECT COUNT(*) FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version")
    fun observeExtractedCount(docSha: String, version: Int): Flow<Int>

    /** LB4 Details "Text found: on n of m pages": pages with any extracted text. */
    @Query(
        "SELECT COUNT(*) FROM extracted_page WHERE docSha = :docSha AND pipelineVersion = :version " +
            "AND status = 'OK' AND length(trim(text)) > 0",
    )
    suspend fun pagesWithText(docSha: String, version: Int): Int

    /** Everything for a document, on remove (A3 data deletion). */
    @Query("DELETE FROM extracted_page WHERE docSha = :docSha")
    suspend fun deletePages(docSha: String)
}

/** Speech units and chapters (§4.2). */
@Dao
interface ExtractDao {
    @Upsert
    suspend fun saveUnits(units: List<SpeechUnitEntity>)

    @Upsert
    suspend fun saveChapters(chapters: List<ChapterEntity>)

    @Query("SELECT * FROM speech_unit WHERE docSha = :docSha AND pipelineVersion = :version ORDER BY unitIndex")
    suspend fun units(docSha: String, version: Int): List<SpeechUnitEntity>

    @Query("SELECT * FROM chapter WHERE docSha = :docSha AND pipelineVersion = :version ORDER BY chapterIndex")
    suspend fun chapters(docSha: String, version: Int): List<ChapterEntity>

    @Query("DELETE FROM speech_unit WHERE docSha = :docSha")
    suspend fun deleteUnits(docSha: String)

    @Query("DELETE FROM chapter WHERE docSha = :docSha")
    suspend fun deleteChapters(docSha: String)
}

private const val HASH = 31
