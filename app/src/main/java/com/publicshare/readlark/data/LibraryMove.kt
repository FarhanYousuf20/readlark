// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * F09 "Keep library out of backups" (ARCHITECTURE §13). Backup rules are static, so the switch
 * works by moving the library database between the default database folder (backed up) and
 * `noBackupFilesDir/db/` (never backed up). Runs once per start in the main process, before Room
 * opens the database and before the playback service can start ([settle]).
 *
 * The move: journal, WAL checkpoint, copy to `<target>.tmp`, fsync, rename, delete the source, delete
 * the journal. The source is only deleted once the complete copy has its final name, so a crash at
 * any point leaves one whole database: the next start finishes the move if the rename happened, or
 * rolls it back if not (M4). The app never opens two live copies. [crash] is for that test only.
 */
class LibraryMove(
    private val backedUp: File,
    private val outOfBackups: File,
    private val journal: File,
    private val crash: (Step) -> Unit = {},
) {
    /** The points the M4 test stops at, in order. */
    enum class Step { JOURNAL, CHECKPOINT, COPY_HALF, COPY, FSYNC, RENAME, DELETE }

    /**
     * Finishes or rolls back an interrupted move, then puts the database where [keepOutOfBackups]
     * wants it. Returns the file Room must open. A move that fails (no space, say) is rolled back and
     * the database is opened where it was: the switch never costs the library.
     */
    @Suppress("SwallowedException") // a failed move is handled by rolling it back; the library stays where it was
    fun settle(keepOutOfBackups: Boolean): File {
        // Even the roll-back failed (a damaged database, the disk): open the library where it is, so
        // the app still starts instead of crashing at every launch (crash and ANR audit, 9 Dec 2026).
        val whereItIs = {
            val want = if (keepOutOfBackups) outOfBackups else backedUp
            want.takeIf { it.exists() } ?: listOf(backedUp, outOfBackups).firstOrNull { it.exists() } ?: backedUp
        }
        return try {
            settleOrThrow(keepOutOfBackups)
        } catch (e: SQLiteException) {
            whereItIs()
        } catch (e: IOException) {
            whereItIs()
        }
    }

    @Suppress("SwallowedException") // a failed move is rolled back; the library stays where it was
    private fun settleOrThrow(keepOutOfBackups: Boolean): File {
        recover()
        val want = if (keepOutOfBackups) outOfBackups else backedUp
        val other = if (keepOutOfBackups) backedUp else outOfBackups
        return when {
            want.exists() && other.exists() -> want.also { setAside(other) }
            want.exists() || !other.exists() -> want
            else -> try {
                move(other, want)
                want
            } catch (e: IOException) {
                recover() // the source is whole: undo the partial copy and stay put
                other
            } catch (e: SQLiteException) {
                recover() // the checkpoint failed (a damaged or full database): undo, stay put
                other
            }
        }
    }

    private fun move(from: File, to: File) {
        to.parentFile?.mkdirs()
        writeJournal(from, to)
        crash(Step.JOURNAL)
        checkpoint(from)
        crash(Step.CHECKPOINT)
        val tmp = tmpOf(to)
        copy(from, tmp)
        crash(Step.FSYNC)
        if (!tmp.renameTo(to)) throw IOException("rename failed")
        crash(Step.RENAME)
        deleteDatabase(from)
        crash(Step.DELETE)
        journal.delete()
    }

    /** After a crash: if the copy got its final name, finish (delete the source); else undo the copy. */
    private fun recover() {
        if (!journal.exists()) return
        val entry = readJournal()
        if (entry == null) {
            // A torn journal can only come before the move began: nothing else changed yet.
            journal.delete()
            return
        }
        val (from, to) = entry
        val tmp = tmpOf(to)
        if (to.exists() && !tmp.exists()) {
            deleteDatabase(from) // renamed: the move is done but for the cleanup
        } else {
            tmp.delete() // not renamed: the source is whole and is still the library
        }
        journal.delete()
    }

    /** Makes the database one file: everything in the WAL goes into it. Refuses if any is left. */
    private fun checkpoint(db: File) {
        SQLiteDatabase.openDatabase(db.path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
            sql.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }
        val wal = File(db.path + WAL)
        if (wal.exists() && wal.length() > 0) throw IOException("WAL not empty after checkpoint")
    }

    private fun copy(from: File, tmp: File) {
        FileOutputStream(tmp).use { out ->
            from.inputStream().use { input -> pump(input, out, half = from.length() / 2) }
            crash(Step.COPY)
            out.fd.sync()
        }
    }

    /** Copies all of [input] to [out]; the M4 test may stop it once [half] the bytes are written. */
    private fun pump(input: java.io.InputStream, out: FileOutputStream, half: Long) {
        val buffer = ByteArray(BUFFER)
        var written = 0L
        var n = input.read(buffer)
        while (n >= 0) {
            out.write(buffer, 0, n)
            if (written < half && written + n >= half) crash(Step.COPY_HALF)
            written += n
            n = input.read(buffer)
        }
    }

    private fun writeJournal(from: File, to: File) {
        journal.parentFile?.mkdirs()
        val tmp = File(journal.path + TMP)
        FileOutputStream(tmp).use {
            it.write(JSONObject().put(FROM, from.path).put(TO, to.path).toString().toByteArray())
            it.fd.sync()
        }
        if (!tmp.renameTo(journal)) throw IOException("journal rename failed")
    }

    @Suppress("SwallowedException") // a torn journal means the move never began; null says so
    private fun readJournal(): Pair<File, File>? = try {
        val json = JSONObject(journal.readText())
        File(json.getString(FROM)) to File(json.getString(TO))
    } catch (e: org.json.JSONException) {
        null
    }

    /** Both copies exist with no move under way (a restore, say): keep the wanted one; set the other aside. */
    private fun setAside(db: File) {
        val bak = File(db.path + BAK)
        bak.delete()
        db.renameTo(bak)
        SIDE_FILES.forEach { File(db.path + it).delete() }
    }

    companion object {
        const val JOURNAL = "db-move.json"
        private const val FROM = "from"
        private const val TO = "to"
        private const val BAK = ".bak"
        const val WAL = "-wal"
        private const val BUFFER = 64 * 1024
    }
}

private const val TMP = ".tmp"
private val SIDE_FILES = listOf(LibraryMove.WAL, "-shm", "-journal")

private fun tmpOf(db: File) = File(db.path + TMP)

/** A SQLite database and its side files. */
private fun deleteDatabase(db: File) {
    db.delete()
    SIDE_FILES.forEach { File(db.path + it).delete() }
}
