// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.library.DocumentEntity
import com.publicshare.readlark.data.library.FileState
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.text.DocSha
import com.publicshare.readlark.ui.screens.paste.PASTE_LIMIT
import com.publicshare.readlark.ui.screens.paste.defaultPasteTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

sealed interface PasteOutcome {
    data class Saved(val docSha: String, val alreadyInLibrary: Boolean) : PasteOutcome

    /** Over [PASTE_LIMIT] (U28); the screen never offers Save then, so this is a guard. */
    data object TooLong : PasteOutcome

    /** E-STO-02 */
    data object NoSpace : PasteOutcome

    data object Failed : PasteOutcome
}

/**
 * F01 Paste: saves the text as `library/<docSha>.txt` (docSha = SHA-256 of the NFKC UTF-8 text,
 * §4.1), written to a temporary file and renamed, so a crash leaves no half text. The same text
 * twice is one book. The text is the document, so it lives with the PDFs in `noBackupFilesDir`,
 * never in the extraction cache, and never in a log.
 */
class PasteSaver @Inject constructor(
    private val storage: AppStorage,
    private val library: LibraryDao,
    private val clock: Clock,
) {
    suspend fun save(text: String, title: String): PasteOutcome = withContext(Dispatchers.IO) {
        if (text.isBlank() || text.length > PASTE_LIMIT) return@withContext PasteOutcome.TooLong
        val docSha = DocSha.ofPaste(text)
        val existing = library.get(docSha)
        val bytes = text.toByteArray(Charsets.UTF_8)
        val dir = storage.libraryDir.apply { mkdirs() }
        val target = File(dir, "$docSha$EXTENSION")
        if (existing != null) {
            // Audit DS-05: after a restore the row is back but its text is not (I9); pasting the same text
            // again puts the file back, so the book is no longer missing.
            if (existing.fileState != FileState.PRESENT || !target.isFile) {
                if (!write(target, bytes)) return@withContext PasteOutcome.Failed
                library.setFileState(docSha, FileState.PRESENT)
            }
            return@withContext PasteOutcome.Saved(docSha, alreadyInLibrary = true)
        }
        if (bytes.size > LARGE_WRITE && storage.freeBytes() - bytes.size < PdfCopy.FREE_SPACE_FLOOR) {
            return@withContext PasteOutcome.NoSpace
        }
        if (!write(target, bytes)) return@withContext PasteOutcome.Failed
        val now = clock.millis()
        library.insert(
            DocumentEntity(
                docSha = docSha,
                title = title.trim().ifEmpty { defaultPasteTitle(text) },
                sourceType = SourceType.PASTE,
                pageCount = 1,
                byteSize = bytes.size.toLong(),
                fileState = FileState.PRESENT,
                linkedUri = null,
                importedAt = now,
                lastOpenedAt = now,
            ),
        )
        PasteOutcome.Saved(docSha, alreadyInLibrary = false)
    }

    @Suppress("SwallowedException") // A failed write is reported as Failed; the text stays on screen.
    private fun write(target: File, bytes: ByteArray): Boolean {
        val tmp = File(target.parentFile, ".paste-${UUID.randomUUID()}.tmp")
        return try {
            FileOutputStream(tmp).use {
                it.write(bytes)
                it.fd.sync()
            }
            tmp.renameTo(target)
        } catch (e: IOException) {
            false
        } finally {
            tmp.delete()
        }
    }

    companion object {
        const val EXTENSION = ".txt"

        /** 00-overview: the free-space check applies to writes over 1 MB. */
        private const val LARGE_WRITE = 1024 * 1024
    }
}
