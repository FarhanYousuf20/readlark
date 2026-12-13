// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P4-01: library.db keeps one row per docSha, lists last read first and drops a position with its book. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryDaoTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        LibraryDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val library = db.library()
    private val positions = db.positions()

    @After fun close() = db.close()

    private fun doc(sha: String, title: String, at: Long) =
        DocumentEntity(sha, title, SourceType.PDF, 312, 4_200_000, FileState.PRESENT, null, at, at)

    @Test fun theSameFileImportedTwiceKeepsTheFirstRow() = runTest {
        library.insert(doc("a", "First title", 1))
        library.insert(doc("a", "Second title", 2))
        assertEquals("First title", library.get("a")?.title)
    }

    @Test fun listsLastReadFirst() = runTest {
        library.insert(doc("a", "A", 1))
        library.insert(doc("b", "B", 2))
        library.insert(doc("c", "C", 3))
        library.markOpened("a", 10)
        assertEquals(listOf("a", "c", "b"), library.observeLibrary().first().map { it.document.docSha })
    }

    @Test fun positionIsSavedAndRemovedWithItsBook() = runTest {
        library.insert(doc("a", "A", 1))
        positions.save(ReadingPositionEntity("a", 128, 4_051, 1, 410, 5))
        assertEquals(128, library.observeLibrary().first().single().position?.page)
        library.delete("a")
        assertNull(positions.get("a"))
    }

    @Test fun restoredBooksCanBeMarkedMissing() = runTest {
        library.insert(doc("a", "A", 1))
        library.setFileState("a", FileState.MISSING)
        assertEquals(FileState.MISSING, library.get("a")?.fileState)
    }
}
