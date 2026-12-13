// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import com.publicshare.readlark.tts.api.WavWriter
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The canonical 44-byte WAV header our writers produce (ARCHITECTURE §8.2: the header carries the
 * final sizes, written first). [isComplete] is the length check of I2: a file is whole only if its
 * length is exactly the header plus the data size the header declares.
 */
object Wav {
    const val HEADER_BYTES = 44
    const val SAMPLE_RATE = 24_000
    private const val RIFF_EXTRA = 36
    private const val BYTES_PER_SAMPLE = 2
    private const val RIFF_SIZE_AT = 4
    private const val RIFF_AT = 0
    private const val WAVE_AT = 8
    private const val DATA_TAG_AT = 36
    private const val TAG = 4
    private const val DATA_SIZE_AT = 40

    /** The header for [dataBytes] of 24 kHz mono 16-bit PCM: the writers' own (`:tts-api`). */
    fun header(dataBytes: Int): ByteArray = WavWriter.header(dataBytes)

    /** Microseconds of audio in [dataBytes] of PCM. */
    fun durationUs(dataBytes: Long): Long = dataBytes / BYTES_PER_SAMPLE * MICROS / SAMPLE_RATE

    /**
     * True only for a whole file: right magic numbers, and length = header + declared data (I2). A file
     * that goes or shrinks while it is read is not whole (crash and ANR audit, 9 Dec 2026).
     */
    @Suppress("SwallowedException") // a file that cannot be read whole is simply not complete
    fun isComplete(file: File): Boolean {
        if (!file.isFile || file.length() < HEADER_BYTES) return false
        val header = ByteArray(HEADER_BYTES)
        val read = try {
            RandomAccessFile(file, "r").use { it.readFully(header) }
            true
        } catch (e: java.io.IOException) {
            false
        }
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val magic = String(header, RIFF_AT, TAG, Charsets.US_ASCII) == "RIFF" &&
            String(header, WAVE_AT, TAG * 2, Charsets.US_ASCII) == "WAVEfmt " &&
            String(header, DATA_TAG_AT, TAG, Charsets.US_ASCII) == "data"
        val data = b.getInt(DATA_SIZE_AT).toLong() and UINT
        return read && magic && b.getInt(RIFF_SIZE_AT).toLong() and UINT == RIFF_EXTRA + data &&
            file.length() == HEADER_BYTES + data
    }

    /** The PCM bytes a whole file declares. */
    fun dataBytes(file: File): Long = file.length() - HEADER_BYTES

    private const val MICROS = 1_000_000L
    private const val UINT = 0xFFFFFFFFL
}
