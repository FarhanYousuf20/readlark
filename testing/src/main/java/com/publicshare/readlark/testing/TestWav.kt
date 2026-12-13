// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** Minimal WAV helpers for fakes: 24 kHz mono PCM16, the app's segment format (ARCHITECTURE §8.1). */
object TestWav {
    const val SAMPLE_RATE = 24_000
    const val HEADER_BYTES = 44
    private const val BYTES_PER_SAMPLE = 2
    private const val MILLIS = 1000L
    private const val RIFF_PREAMBLE = 8 // "RIFF" and the size field are not counted
    private const val FMT_CHUNK_BYTES = 16
    private const val FORMAT_PCM: Short = 1
    private const val CHANNELS_MONO: Short = 1
    private const val BITS_PER_SAMPLE: Short = 16

    private fun tag(name: String) = name.toByteArray(Charsets.US_ASCII)

    fun samplesFor(millis: Long): Long = millis * SAMPLE_RATE / MILLIS

    /** Writes a complete WAV of silence lasting [millis]. */
    fun writeSilence(out: File, millis: Long) = write(out, millis, tone = false)

    /**
     * Writes a complete WAV lasting [millis] of a 440 Hz tone at about -12 dBFS: audible to the
     * pacing step (ARCHITECTURE §5.5), which trims an engine's silent edges.
     */
    fun writeTone(out: File, millis: Long) = write(out, millis, tone = true)

    private fun write(out: File, millis: Long, tone: Boolean) {
        val dataBytes = (samplesFor(millis) * BYTES_PER_SAMPLE).toInt()
        val header = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(tag("RIFF"))
            putInt(HEADER_BYTES - RIFF_PREAMBLE + dataBytes)
            put(tag("WAVE"))
            put(tag("fmt "))
            putInt(FMT_CHUNK_BYTES)
            putShort(FORMAT_PCM)
            putShort(CHANNELS_MONO)
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * BYTES_PER_SAMPLE)
            putShort(BYTES_PER_SAMPLE.toShort())
            putShort(BITS_PER_SAMPLE)
            put(tag("data"))
            putInt(dataBytes)
        }
        out.outputStream().use {
            it.write(header.array())
            it.write(if (tone) toneBytes(dataBytes / BYTES_PER_SAMPLE) else ByteArray(dataBytes))
        }
    }

    private fun toneBytes(samples: Int): ByteArray {
        val data = ByteBuffer.allocate(samples * BYTES_PER_SAMPLE).order(ByteOrder.LITTLE_ENDIAN)
        repeat(samples) { data.putShort((TONE_LEVEL * sin(2 * PI * TONE_HZ * it / SAMPLE_RATE)).toInt().toShort()) }
        return data.array()
    }

    private const val TONE_HZ = 440.0
    private const val TONE_LEVEL = 8_000.0

    /** Duration in ms of a WAV written by [writeSilence], from its header. */
    fun durationMillis(file: File): Long {
        val header = ByteBuffer.wrap(file.readBytes(), 0, HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        val dataBytes = header.getInt(HEADER_BYTES - Int.SIZE_BYTES)
        return dataBytes / BYTES_PER_SAMPLE * MILLIS / SAMPLE_RATE
    }
}
