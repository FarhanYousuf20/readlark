// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

class PdfCopyTest {
    @TempDir lateinit var dir: File

    private val plenty = { Long.MAX_VALUE }
    private val pdf = "%PDF-1.7\n".toByteArray() + ByteArray(300_000) { (it % 251).toByte() }

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun copy(
        bytes: ByteArray,
        declared: Long? = bytes.size.toLong(),
        free: () -> Long = plenty,
        max: Long = PdfCopy.MAX_BYTES,
    ) = PdfCopy.copy(ByteArrayInputStream(bytes), dir, declared, free, PdfCopy.Limits(maxBytes = max))

    private fun leftovers() = dir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }

    @Test fun storesThePdfUnderItsHash() {
        val r = copy(pdf) as PdfCopy.Result.Copied
        assertEquals(sha(pdf), r.docSha)
        assertEquals(File(dir, "${sha(pdf)}.pdf"), r.file)
        assertTrue(r.file.readBytes().contentEquals(pdf))
        assertFalse(r.existed)
        assertTrue(leftovers().isEmpty())
    }

    @Test fun theSameFileTwiceIsOneEntry() {
        copy(pdf)
        val again = copy(pdf, declared = null) as PdfCopy.Result.Copied
        assertTrue(again.existed)
        assertEquals(1, dir.listFiles().orEmpty().size)
    }

    @Test fun aHeaderWithinTheFirst1024BytesCounts() {
        val padded = ByteArray(1000) { ' '.code.toByte() } + pdf
        assertTrue(copy(padded) is PdfCopy.Result.Copied)
    }

    @Test fun aStreamThatTricklesBytesIsReadWhole() {
        val trickle = object : java.io.FilterInputStream(ByteArrayInputStream(pdf)) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, 3))
        }
        val r = PdfCopy.copy(trickle, dir, null, plenty) as PdfCopy.Result.Copied
        assertEquals(sha(pdf), r.docSha)
    }

    @Test fun aDocxIsNotAPdfAndNothingIsStored() {
        val docx = "PK\u0003\u0004".toByteArray() + ByteArray(5_000)
        assertEquals(PdfCopy.Result.NotPdf, copy(docx))
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test fun tooLargeStopsBeforeOrDuringTheCopy() {
        assertEquals(PdfCopy.Result.TooLarge, copy(pdf, max = 1_000))
        assertEquals(PdfCopy.Result.TooLarge, copy(pdf, declared = null, max = 100_000)) // size unknown up front
        assertTrue(leftovers().isEmpty())
    }

    @Test fun lowSpaceStopsBeforeOrDuringTheCopy() {
        val floor = PdfCopy.FREE_SPACE_FLOOR
        assertEquals(PdfCopy.Result.NoSpace, copy(pdf, free = { floor + 1_000 }))
        var free = floor + 10L * 1024 * 1024
        val big = pdf + ByteArray(3 * 1024 * 1024)
        // Checked every 1 MB: 10 MB spare, then 4, then 2 MB short of the floor.
        val shrinking = { free.also { free -= 6L * 1024 * 1024 } }
        assertEquals(PdfCopy.Result.NoSpace, copy(big, declared = null, free = shrinking))
        assertTrue(leftovers().isEmpty())
    }

    @Test fun aBrokenStreamLeavesNothingBehind() {
        val broken = object : InputStream() {
            var n = 0
            override fun read(): Int = if (n < pdf.size / 2) pdf[n++].toInt() and 0xFF else throw IOException("revoked")
        }
        assertThrows<IOException> { PdfCopy.copy(broken, dir, null, plenty) }
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }
}
