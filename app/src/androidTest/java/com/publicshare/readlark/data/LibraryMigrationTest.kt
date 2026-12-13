// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import com.publicshare.readlark.data.settings.ReadingMode
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1 (TEST_STRATEGY §3): every exported library.db schema, filled with real rows, migrates to the
 * current version and opens in Room with every book and position intact. A version without a
 * migration fails here, because the library database has no destructive fallback.
 */
@RunWith(AndroidJUnit4::class)
class LibraryMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule val helper = MigrationTestHelper(instrumentation, LibraryDatabase::class.java)

    /** Exported schema versions, from the assets the Room plugin adds to this test APK. */
    private val versions: List<Int> = instrumentation.context.assets
        .list(LibraryDatabase::class.java.name).orEmpty()
        .mapNotNull { it.removeSuffix(".json").toIntOrNull() }
        .sorted()

    @Test fun everyExportedVersionIsPackaged() {
        assertTrue("no library.db schemas in the test APK", versions.isNotEmpty())
        assertEquals("schema versions have a gap: $versions", (1..versions.last()).toList(), versions)
    }

    @Test fun everyVersionMigratesWithItsRows() = versions.forEach { from ->
        val name = "migration-$from.db"
        instrumentation.targetContext.deleteDatabase(name)
        helper.createDatabase(name, from).use { db -> SampleRows.insert(db, from) }
        helper.runMigrationsAndValidate(name, versions.last(), true).close()
        val room = Room.databaseBuilder(instrumentation.targetContext, LibraryDatabase::class.java, name).build()
        try {
            runTest {
                val books = room.library().observeLibrary().first()
                assertEquals("from v$from", SampleRows.TITLES, books.map { it.document.title })
                val position = room.positions().get(SampleRows.SHA_READ)
                assertEquals(SampleRows.PAGE, position?.page)
                assertEquals(SampleRows.OFFSET, position?.charOffset)
                assertEquals(FileState.MISSING, room.library().get(SampleRows.SHA_MISSING)?.fileState)
                // v2 added the book's own speed: a book from before keeps the app default (null).
                val speed = room.library().get(SampleRows.SHA_READ)?.speedTenths
                assertEquals("from v$from", if (from >= 2) SampleRows.SPEED else null, speed)
                // v3 added the book's own view: a book from before keeps the app setting (null).
                val mode = room.library().get(SampleRows.SHA_READ)?.readingMode
                assertEquals("from v$from", if (from >= 3) ReadingMode.REFLOW else null, mode)
            }
        } finally {
            room.close()
            instrumentation.targetContext.deleteDatabase(name)
            // The helper's lock file is not removed by deleteDatabase; leave nothing behind for the I9 test.
            instrumentation.targetContext.getDatabasePath("$name.lck").delete()
        }
    }
}

/** Real-looking rows for each released schema version. Add a branch when a version changes the tables. */
private object SampleRows {
    const val SHA_READ = "9f2c4e1a0b7d3c5e8f6a2b4c1d0e9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c3d2e"
    const val SHA_MISSING = "1a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f708192a3b4c5d6e7f809"
    const val PAGE = 128
    const val OFFSET = 4051
    val TITLES = listOf("The Quiet Engine", "Notes on Rivers")

    const val SPEED = 14

    fun insert(db: androidx.sqlite.db.SupportSQLiteDatabase, version: Int) {
        check(version in 1..3) { "add sample rows for schema version $version" }
        // v2 added speedTenths, v3 readingMode, as the last columns of document.
        val speed = (if (version >= 2) ", $SPEED" else "") + (if (version >= 3) ", 'REFLOW'" else "")
        val missingSpeed = (if (version >= 2) ", NULL" else "") + (if (version >= 3) ", NULL" else "")
        db.execSQL(
            "INSERT INTO document VALUES " +
                "(?, ?, 'PDF', 312, 4200000, 'PRESENT', NULL, 1764000000000, 1764900000000$speed)",
            arrayOf(SHA_READ, TITLES[0]),
        )
        db.execSQL(
            "INSERT INTO document VALUES " +
                "(?, ?, 'PDF', 48, 900000, 'MISSING', NULL, 1764000000000, 1764800000000$missingSpeed)",
            arrayOf(SHA_MISSING, TITLES[1]),
        )
        db.execSQL(
            "INSERT INTO reading_position VALUES (?, ?, ?, 1, 410, 1764900000000)",
            arrayOf<Any>(SHA_READ, PAGE, OFFSET),
        )
    }
}
