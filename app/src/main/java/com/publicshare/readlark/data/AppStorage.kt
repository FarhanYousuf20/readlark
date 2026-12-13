// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Every place the app keeps data (A3, ARCHITECTURE §13), in one class so I9 has one place to check.
 * Backed up: the library database and DataStore only. Everything else is essential-but-local or
 * rebuildable and lives in `noBackupFilesDir`. Nothing the app depends on ever lives in `cacheDir`.
 */
@Singleton
class AppStorage @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * The library database this start opens: where [LibraryMove] settled it in `ReadlarkApp`, else
     * wherever one exists (the backed-up place first). Only one is ever live (F09).
     */
    val libraryDb: File get() = settled ?: libraryDbOutOfBackups.takeIf { it.exists() && !libraryDbBackedUp.exists() }
        ?: libraryDbBackedUp

    /** `library.db` in the default database directory: backed up (§13). */
    val libraryDbBackedUp: File get() = context.getDatabasePath(LIBRARY_DB)

    /** `db/library.db` in `noBackupFilesDir`: where "Keep library out of backups" moves it. */
    val libraryDbOutOfBackups: File get() = File(context.noBackupFilesDir, "$DB_DIR/$LIBRARY_DB")

    /** The move's journal (§13), so a crash mid-move finishes or rolls back at the next start. */
    val libraryMoveJournal: File get() = File(context.noBackupFilesDir, LibraryMove.JOURNAL)

    /** Puts the library where [keepOutOfBackups] wants it, before Room opens it; main process only. */
    /** Whether the library lives out of backups now: the move keeps it there when settings cannot be read. */
    fun libraryOutOfBackupsNow(): Boolean = libraryDbOutOfBackups.exists() && !libraryDbBackedUp.exists()

    fun settleLibrary(keepOutOfBackups: Boolean): File =
        LibraryMove(libraryDbBackedUp, libraryDbOutOfBackups, libraryMoveJournal).settle(keepOutOfBackups)
            .also { settled = it }

    /** `extract.db`: the extraction cache, rebuilt from the PDF if lost. */
    val extractDb: File get() = File(context.noBackupFilesDir, EXTRACT_DB)

    /** Imported PDFs, `library/<docSha>.pdf`. */
    val libraryDir: File get() = File(context.noBackupFilesDir, LIBRARY_DIR)

    /** Segment audio, `segments/<docSha>/<key>.wav` (ARCHITECTURE §8.1). Its index is `segindex.db`. */
    val segmentsDir: File get() = File(context.noBackupFilesDir, SEGMENTS_DIR)

    /** Voice models, `models/<sha>/` (§14). */
    val modelsDir: File get() = File(context.noBackupFilesDir, MODELS_DIR)

    /** Engine benchmarks and crash markers (A3). */
    val enginesDir: File get() = File(context.noBackupFilesDir, ENGINES_DIR)

    /** The diagnostics ring log (F10). */
    val diagnosticsDir: File get() = File(context.noBackupFilesDir, DIAGNOSTICS_DIR)

    /** Usable space on the volume that holds the library (the folder may not exist yet; this one does). */
    fun freeBytes(): Long = context.noBackupFilesDir.usableSpace

    companion object {
        const val LIBRARY_DB = "library.db"
        const val DB_DIR = "db"

        /** Set once per process by [settleLibrary]. */
        @Volatile private var settled: File? = null
        const val EXTRACT_DB = "extract.db"
        const val LIBRARY_DIR = "library"
        const val SEGMENTS_DIR = "segments"
        const val MODELS_DIR = "models"
        const val ENGINES_DIR = "engines"
        const val DIAGNOSTICS_DIR = "diag" // A3

        /** The DataStore file name; it lives in `filesDir/datastore/` and is backed up. */
        const val SETTINGS_STORE = "settings"
    }
}
