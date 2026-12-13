// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

/**
 * M4 (F09-AT06, I9): the library move killed at random points, 50 times. Each round is a start that
 * dies at a random step of the move (or not at all), with the switch set at random, then a clean
 * start: the library opens intact with every row, SQLite finds no fault, and exactly one copy is
 * left, with no journal or temp file. A row is added between rounds, so a lost write would show.
 * The databases live in their own folders, away from the app's.
 */
@RunWith(AndroidJUnit4::class)
class LibraryMoveTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.noBackupFilesDir, "m4-test")
    private val backedUp = File(root, "databases/library.db")
    private val outOfBackups = File(root, "no_backup/db/library.db")
    private val journal = File(root, "no_backup/${LibraryMove.JOURNAL}")

    private class Death : RuntimeException("process killed")

    @Before fun fresh() {
        root.deleteRecursively()
        backedUp.parentFile!!.mkdirs()
    }

    @After fun tidy() {
        root.deleteRecursively()
    }

    @Test fun aDatabaseErrorDuringTheMoveRollsBackAndTheAppStillStarts() = runBlocking {
        // Crash and ANR audit: a damaged or full database used to crash every launch from here.
        var place = LibraryMove(backedUp, outOfBackups, journal).settle(false)
        addRow(place, 0)
        place = LibraryMove(backedUp, outOfBackups, journal) {
            if (it == LibraryMove.Step.CHECKPOINT) throw SQLiteException("database disk image is malformed")
        }.settle(true)
        assertEquals("rolled back: the library stays where it was", backedUp, place)
        assertFalse("no journal left", journal.exists())
        assertEquals("every row", 1, count(place))
    }

    @Test fun m4KilledAtRandomPointsTheLibraryAlwaysOpensIntact() = runBlocking {
        val random = Random(SEED)
        var rows = 0
        val died = mutableSetOf<LibraryMove.Step>()
        var place = LibraryMove(backedUp, outOfBackups, journal).settle(false)
        rows += addRow(place, rows)
        repeat(ROUNDS) { round ->
            val keepOut = random.nextBoolean()
            val dieAt = LibraryMove.Step.entries.getOrNull(random.nextInt(LibraryMove.Step.entries.size + 1))
            try {
                LibraryMove(backedUp, outOfBackups, journal) { if (it == dieAt) throw Death() }.settle(keepOut)
            } catch (@Suppress("SwallowedException") e: Death) {
                died += dieAt!! // the process died here; the next start must cope
            }
            place = LibraryMove(backedUp, outOfBackups, journal).settle(random.nextBoolean())
            val label = "round $round, died at $dieAt"
            assertEquals("$label: one live copy", 1, listOf(backedUp, outOfBackups).count { it.exists() })
            assertTrue(label, place.exists())
            assertFalse("$label: no journal left", journal.exists())
            val temp = File(backedUp.path + ".tmp").exists() || File(outOfBackups.path + ".tmp").exists()
            assertFalse("$label: no temp copy left", temp)
            assertEquals("$label: every row", rows, count(place))
            assertTrue("$label: integrity", integrityOk(place))
            rows += addRow(place, rows)
        }
        assertEquals("every step of the move was killed at least once", LibraryMove.Step.entries.toSet(), died)
    }

    private suspend fun addRow(db: File, n: Int): Int = withDb(db) {
        it.library().insert(DocumentEntity("m4-$n", "Book $n", SourceType.PDF, 10, 0, FileState.PRESENT, null, 1, 1))
        1
    }

    private suspend fun count(db: File): Int = withDb(db) { it.library().observeLibrary().first().size }

    private suspend fun integrityOk(db: File): Boolean = withDb(db) { room ->
        room.openHelper.readableDatabase.query("PRAGMA integrity_check").use {
            it.moveToFirst() && it.getString(0) == "ok"
        }
    }

    private suspend fun <T> withDb(db: File, block: suspend (LibraryDatabase) -> T): T {
        val room = Room.databaseBuilder(context, LibraryDatabase::class.java, db.absolutePath).build()
        return try {
            block(room)
        } finally {
            room.close()
        }
    }

    private companion object {
        const val ROUNDS = 50
        const val SEED = 413L
    }
}
