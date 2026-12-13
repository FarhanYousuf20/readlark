// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import com.publicshare.readlark.text.toHex
import java.util.UUID

/**
 * Copies a PDF into the library while hashing it (ARCHITECTURE §13 "Import by copying"): the
 * SHA-256 of the bytes is the document's key, so the same file is stored once. The copy goes to a
 * temporary file in the same folder and is renamed into place only when complete, so a failed or
 * cancelled copy leaves nothing behind. Plain JVM, so it is tested without Android.
 */
object PdfCopy {
    sealed interface Result {
        /** Stored as `<docSha>.pdf`; [existed] when that file was already in the library. */
        data class Copied(val docSha: String, val file: File, val existed: Boolean) : Result

        /** No `%PDF-` header in the first 1024 bytes (E-IMP-01). */
        data object NotPdf : Result

        /** Over [Limits.maxBytes] (A5 T-02; E-IMP-03). */
        data object TooLarge : Result

        /** Free space would drop below [Limits.floor] (00-overview low-storage rule; E-STO-02). */
        data object NoSpace : Result

        /** The user cancelled (LB2's Cancel); nothing is left behind. */
        data object Cancelled : Result
    }

    /** [maxBytes]: F01 size limit [A] (A5 T-02). [floor]: free space kept after the write (00-overview). */
    data class Limits(val maxBytes: Long = MAX_BYTES, val floor: Long = FREE_SPACE_FLOOR)

    /** [A] F01 size limit (A5 T-02). */
    const val MAX_BYTES = 500L * 1024 * 1024

    /** 00-overview: free space must stay above 200 MB after every write over 1 MB. */
    const val FREE_SPACE_FLOOR = 200L * 1024 * 1024

    /** PDF readers accept the header anywhere in the first 1024 bytes. */
    const val HEADER_WINDOW = 1024

    private val MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
    private const val CHUNK = 64 * 1024
    private const val SPACE_CHECK_EVERY = 1024L * 1024

    /**
     * [declaredSize] is the size the provider reports, if any; [freeBytes] reads the free space of
     * the library's volume. Throws the stream's IOException after removing the partial copy.
     */
    fun copy(
        input: InputStream,
        libraryDir: File,
        declaredSize: Long?,
        freeBytes: () -> Long,
        limits: Limits = Limits(),
    ): Result = copy(input, libraryDir, declaredSize, Budget(freeBytes, limits))

    /** As above, with a [Budget] that can also be [Budget.cancelled] (LB2's Cancel). */
    fun copy(input: InputStream, libraryDir: File, declaredSize: Long?, budget: Budget): Result {
        val head = input.readUpTo(HEADER_WINDOW)
        return precheck(head, declaredSize, budget.freeBytes, budget.limits)
            ?: copyChecked(input, head, libraryDir, budget)
    }

    /** What a copy may use: [freeBytes] of the volume, the [limits], and whether to stop now. */
    class Budget(
        val freeBytes: () -> Long,
        val limits: Limits = Limits(),
        val cancelled: () -> Boolean = { false },
    )

    private fun precheck(head: ByteArray, declaredSize: Long?, freeBytes: () -> Long, limits: Limits): Result? =
        when {
            !head.containsMagic() -> Result.NotPdf
            declaredSize == null -> null
            declaredSize > limits.maxBytes -> Result.TooLarge
            freeBytes() - declaredSize < limits.floor -> Result.NoSpace
            else -> null
        }

    private fun copyChecked(input: InputStream, head: ByteArray, dir: File, budget: Budget): Result {
        dir.mkdirs()
        val tmp = File(dir, ".import-${UUID.randomUUID()}.tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        var result: Result? = null
        try {
            val stop = FileOutputStream(tmp).use { out ->
                val sink = Sink(out, digest, budget)
                (sink.write(head, head.size) ?: sink.pump(input)).also { if (it == null) out.fd.sync() }
            }
            result = stop ?: place(tmp, dir, digest)
        } finally {
            if (result !is Result.Copied || result.existed) tmp.delete()
        }
        return result
    }

    private fun place(tmp: File, dir: File, digest: MessageDigest): Result.Copied {
        val sha = digest.digest().toHex()
        val target = File(dir, "$sha.pdf")
        val existed = target.exists()
        if (!existed && !tmp.renameTo(target)) throw IOException("rename failed")
        return Result.Copied(sha, target, existed)
    }

    /** Writes and hashes the stream, stopping at the size limit or when space runs low. */
    private class Sink(private val out: OutputStream, private val digest: MessageDigest, private val budget: Budget) {
        private var total = 0L
        private var sinceCheck = 0L

        fun write(bytes: ByteArray, n: Int): Result? {
            total += n
            sinceCheck += n
            val checkSpace = sinceCheck >= SPACE_CHECK_EVERY
            if (checkSpace) sinceCheck = 0
            val stop = when {
                budget.cancelled() -> Result.Cancelled
                total > budget.limits.maxBytes -> Result.TooLarge
                checkSpace && budget.freeBytes() < budget.limits.floor -> Result.NoSpace
                else -> null
            }
            if (stop == null) {
                digest.update(bytes, 0, n)
                out.write(bytes, 0, n)
            }
            return stop
        }

        fun pump(input: InputStream): Result? {
            val buffer = ByteArray(CHUNK)
            var stop: Result? = null
            var n = input.read(buffer)
            while (stop == null && n >= 0) {
                stop = write(buffer, n)
                n = if (stop == null) input.read(buffer) else -1
            }
            return stop
        }
    }

    /** `InputStream.readNBytes` is API 33; minSdk is 28. Reads until [max] bytes or the end. */
    private fun InputStream.readUpTo(max: Int): ByteArray {
        val buffer = ByteArray(max)
        var filled = 0
        while (filled < max) {
            val n = read(buffer, filled, max - filled)
            if (n < 0) break
            filled += n
        }
        return buffer.copyOf(filled)
    }

    private fun ByteArray.containsMagic(): Boolean =
        (0..size - MAGIC.size).any { i -> MAGIC.indices.all { this[i + it] == MAGIC[it] } }
}
