// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.library

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.ChapterEntity
import com.publicshare.readlark.data.extract.ChapterSource
import com.publicshare.readlark.data.extract.ExtractDatabase
import com.publicshare.readlark.data.extract.ExtractedPageEntity
import com.publicshare.readlark.data.extract.PageStatus
import com.publicshare.readlark.data.extract.PauseAfter
import com.publicshare.readlark.data.extract.SpeechUnitEntity
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.playback.DocumentAudio
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.index.Wav
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.segments.index.SegmentIndexDatabase
import com.publicshare.readlark.text.PIPELINE_VERSION
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * F02 Remove, A6 §4 deletion test (F02-AT02's data half): after removal no row, position,
 * extracted page, unit, chapter, segment row or file for the docSha remains; other books keep
 * theirs; a second run (a job resumed after process death, F02-AT06) is harmless.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BookDeletionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val library = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
        .allowMainThreadQueries().build()
    private val extract = Room.inMemoryDatabaseBuilder(context, ExtractDatabase::class.java)
        .allowMainThreadQueries().build()
    private val segments = Room.inMemoryDatabaseBuilder(context, SegmentIndexDatabase::class.java)
        .allowMainThreadQueries().build()
    private val storage = AppStorage(context)
    private val index = SegmentIndex(segments, storage.segmentsDir, { Long.MAX_VALUE })
    private val audio = DocumentAudio(index)
    private val deletion = BookDeletion(library.library(), extract.pages(), extract.extract(), audio, storage)

    @After fun close() {
        library.close()
        extract.close()
        segments.close()
        storage.libraryDir.deleteRecursively()
        storage.segmentsDir.deleteRecursively()
    }

    private suspend fun book(docSha: String, cacheBytes: Int) {
        val doc = DocumentEntity(docSha, "Book $docSha", SourceType.PDF, 3, 9, FileState.PRESENT, null, 1, 1)
        library.library().insert(doc)
        library.positions().save(ReadingPositionEntity(docSha, 2, 40, PIPELINE_VERSION, 300, 5))
        val page = ExtractedPageEntity(docSha, PIPELINE_VERSION, 0, PageStatus.OK, "Text.", null)
        extract.pages().savePages(listOf(page))
        extract.extract().saveUnits(
            listOf(SpeechUnitEntity(docSha, PIPELINE_VERSION, 0, "Text.", "[]", 0, 0, PauseAfter.PARAGRAPH, 4)),
        )
        val chapter = ChapterEntity(docSha, PIPELINE_VERSION, 0, "One", 0, 0, ChapterSource.PAGES)
        extract.extract().saveChapters(listOf(chapter))
        // A real segment, written and committed the way the synthesizer will (P4-06).
        val key = SegmentKey("$docSha-k1")
        val tmp = index.tempFile(key, docSha)
        tmp.writeBytes(Wav.header(cacheBytes - Wav.HEADER_BYTES) + ByteArray(cacheBytes - Wav.HEADER_BYTES))
        index.commit(tmp, key, SegmentMeta(docSha, 1, 0))
        storage.libraryDir.mkdirs()
        File(storage.libraryDir, "$docSha.pdf").writeBytes(ByteArray(COPY_BYTES))
    }

    @Test fun removalLeavesNothingForTheBookAndTouchesNoOtherBook() = runTest {
        book("gone", CACHE_BYTES)
        book("kept", CACHE_BYTES)
        assertEquals(BookDeletion.Sizes(COPY_BYTES.toLong(), CACHE_BYTES.toLong()), deletion.size("gone"))

        val freed = deletion.delete("gone")

        assertEquals((COPY_BYTES + CACHE_BYTES).toLong(), freed)
        assertNull(library.library().get("gone"))
        assertNull(library.positions().get("gone"))
        assertTrue(extract.pages().pages("gone", PIPELINE_VERSION).isEmpty())
        assertTrue(extract.extract().units("gone", PIPELINE_VERSION).isEmpty())
        assertTrue(extract.extract().chapters("gone", PIPELINE_VERSION).isEmpty())
        assertTrue(segments.segments().forDocument("gone").isEmpty())
        assertFalse(File(storage.segmentsDir, "gone").exists())
        assertFalse(File(storage.libraryDir, "gone.pdf").exists())

        assertEquals(2, library.positions().get("kept")?.page)
        assertEquals(1, segments.segments().forDocument("kept").size)
        assertTrue(File(storage.libraryDir, "kept.pdf").exists())
    }

    @Test fun runningItAgainIsHarmless() = runTest {
        book("gone", CACHE_BYTES)
        deletion.delete("gone")
        assertEquals(0L, deletion.delete("gone"))
    }

    @Test fun pastedTextIsRemovedToo() = runTest {
        storage.libraryDir.mkdirs()
        val doc = DocumentEntity("paste", "Notes", SourceType.PASTE, 1, 5, FileState.PRESENT, null, 1, 1)
        library.library().insert(doc)
        File(storage.libraryDir, "paste.txt").writeText("Hello")
        assertEquals(5L, deletion.delete("paste"))
        assertFalse(File(storage.libraryDir, "paste.txt").exists())
    }

    private companion object {
        const val COPY_BYTES = 4_096
        const val CACHE_BYTES = 120_000
    }
}
