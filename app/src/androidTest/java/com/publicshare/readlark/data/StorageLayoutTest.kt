// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.extract.ExtractedPageEntity
import com.publicshare.readlark.data.extract.PageStatus
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.ReadingPositionEntity
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.debug.DebugEntryPoint
import dagger.hilt.android.EntryPointAccessors
import com.publicshare.readlark.data.settings.ThemeMode
import com.publicshare.readlark.segments.index.SegmentEntity
import com.publicshare.readlark.segments.index.SegmentIndexDatabase
import com.publicshare.readlark.segments.index.SegmentState
import com.publicshare.readlark.segments.index.TimingSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * I9 (ARCHITECTURE §18): writes through the real databases and DataStore, plus one PDF, one segment
 * and one model where their writers will put them, then lists the app's folders. No essential file
 * is in cacheDir; the only files where backups look are library.db and DataStore.
 *
 * `scripts/check-backup.sh` (AT-07) runs this with `-e keep true` to leave the files for `bmgr`.
 */
@RunWith(AndroidJUnit4::class)
class StorageLayoutTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val storage = AppStorage(context)
    private val keep = InstrumentationRegistry.getArguments().getString("keep") == "true"
    private val sha = "9f2c4e1a0b7d3c5e8f6a2b4c1d0e9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c3d2e"

    @Test fun essentialFilesAreOutsideCacheAndOnlyTheLibraryAndSettingsAreBackedUp() {
        writeEverything()
        val all = context.dataDir.walkTopDown().filter { it.isFile }.toList()
        // Room keeps an empty cross-process lock, `<db>.lck`, in cacheDir and recreates it at will:
        // not data, so not essential. Everything else we write must stay out of the cache.
        val written = all
            .filter { it.name.startsWith("library.db") || it.name in OURS || it.extension in EXTENSIONS }
            .filterNot { it.extension == "lck" && it.length() == 0L }

        val inCache = written.filter { it.isUnder(context.cacheDir) || it.isUnder(context.codeCacheDir) }
        assertEquals("essential files in cacheDir", emptyList<File>(), inCache)

        val backedUp = all.filter { it.isBackedUp() }.map { it.relativeTo(context.dataDir).path }.sorted()
        assertTrue("library.db is backed up: $backedUp", "databases/library.db" in backedUp)
        assertTrue("settings are backed up: $backedUp", "files/datastore/settings.preferences_pb" in backedUp)
        assertEquals(
            "only the library and settings are backed up",
            emptyList<String>(),
            backedUp.filterNot { it.startsWith("databases/library.db") || it.startsWith("files/datastore/") },
        )

        val local = listOf(storage.extractDb, SegmentIndexDatabase.file(context), pdf(), wav(), model())
        local.forEach {
            assertTrue("${it.path} is in noBackupFilesDir", it.exists() && it.isUnder(context.noBackupFilesDir))
        }
        val databases = context.getDatabasePath("x").parentFile!!.list().orEmpty()
            .filterNot { it.startsWith("library.db") }
        assertEquals("only library.db in the backed-up database folder", emptyList<String>(), databases)
    }

    @After fun clean() {
        if (keep) return
        context.deleteDatabase(AppStorage.LIBRARY_DB)
        context.deleteDatabase(storage.extractDb.absolutePath)
        context.deleteDatabase(SegmentIndexDatabase.file(context).absolutePath)
        File(context.filesDir, "datastore").deleteRecursively()
        listOf(storage.libraryDir, storage.segmentsDir, storage.modelsDir).forEach { it.deleteRecursively() }
    }

    private fun writeEverything() = runBlocking {
        val library = DataModule.libraryDatabase(context, storage)
        library.library().insert(
            DocumentEntity(sha, "The Quiet Engine", SourceType.PDF, 312, 4, FileState.PRESENT, null, 1, 1),
        )
        library.positions().save(ReadingPositionEntity(sha, 128, 4051, 1, 410, 2))
        library.close()

        val extract = DataModule.extractDatabase(context, storage)
        extract.pages().savePages(listOf(ExtractedPageEntity(sha, 1, 1, PageStatus.OK, "Chapter one.", null)))
        extract.close()

        val index = SegmentIndexDatabase.open(context)
        index.segments().upsert(
            SegmentEntity("k1", sha, "system", 10, SegmentState.READY, 4, 1, 0, TimingSource.ESTIMATED, 1),
        )
        index.close()

        // The app's own DataStore: only one may be open on the file per process, and the playback
        // service (P4-08c) opens the app's one in this test process too.
        EntryPointAccessors.fromApplication(context, DebugEntryPoint::class.java).settings()
            .update { it.copy(theme = ThemeMode.DARK) }

        listOf(pdf(), wav(), model()).forEach { it.parentFile!!.mkdirs(); it.writeBytes(byteArrayOf(1, 2, 3)) }
    }

    private fun pdf() = File(storage.libraryDir, "$sha.pdf")

    private fun wav() = File(File(storage.segmentsDir, sha), "k1.wav")

    private fun model() = File(File(storage.modelsDir, "abc"), "model.task")

    private fun File.isUnder(dir: File) = canonicalPath.startsWith(dir.canonicalPath + File.separator)

    /** Mirrors backup_rules.xml and data_extraction_rules.xml (BackupRulesTest keeps those in step). */
    private fun File.isBackedUp(): Boolean {
        val dbDir = context.getDatabasePath("x").parentFile!!
        return (parentFile?.canonicalPath == dbDir.canonicalPath && name in LIBRARY_FILES) ||
            isUnder(File(context.filesDir, "datastore"))
    }

    private companion object {
        val LIBRARY_FILES = setOf("library.db", "library.db-wal", "library.db-shm")
        val OURS = setOf("extract.db", "segindex.db", "settings.preferences_pb")
        val EXTENSIONS = setOf("pdf", "wav", "task", "db", "preferences_pb")
    }
}
