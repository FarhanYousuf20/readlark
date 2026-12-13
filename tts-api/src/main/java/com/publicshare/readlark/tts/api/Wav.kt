// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The one audio format every engine's output is turned into (ARCHITECTURE §5.5). */
object AudioFormat {
    const val SAMPLE_RATE = 24_000
    const val CHANNELS = 1
    const val BITS = 16
    const val BYTES_PER_SAMPLE = 2

    /**
     * ARCHITECTURE §8.3 `renderVersion`: everything after the model that changes the bytes (the
     * resampler, pauses, silence trimming, crossfades). Part of every segment key; bump it with any
     * such change, so old audio is never mixed with new.
     */
    const val RENDER_VERSION = 1
}

/** Mono or interleaved PCM16 at [sampleRate] Hz. */
class Pcm(val sampleRate: Int, val channels: Int, val samples: ShortArray) {
    /** Frames: samples per channel. */
    val frames: Int get() = samples.size / channels

    val durationUs: Long get() = frames.toLong() * MICROS / sampleRate

    private companion object {
        const val MICROS = 1_000_000L
    }
}

/**
 * Writes canonical 44-byte-header WAVs of 24 kHz mono PCM16 (U25). The header carries the final
 * sizes and is written first (ARCHITECTURE §8.2), so a file cut short is never mistaken for whole.
 */
object WavWriter {
    const val HEADER_BYTES = 44
    private const val RIFF_EXTRA = 36
    private const val FMT_SIZE = 16
    private const val PCM_FORMAT: Short = 1

    fun header(
        dataBytes: Int,
        sampleRate: Int = AudioFormat.SAMPLE_RATE,
        channels: Int = AudioFormat.CHANNELS,
    ): ByteArray = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(RIFF_EXTRA + dataBytes)
            put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
            putInt(FMT_SIZE)
            putShort(PCM_FORMAT)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * AudioFormat.BYTES_PER_SAMPLE)
            putShort((channels * AudioFormat.BYTES_PER_SAMPLE).toShort())
            putShort(AudioFormat.BITS.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

    /** Writes [pcm], which must already be 24 kHz mono, to [out]. */
    fun write(out: File, pcm: Pcm) {
        BufferedOutputStream(FileOutputStream(out)).use { it.write(bytes(pcm)) }
    }

    /** [pcm], which must already be 24 kHz mono, as a whole WAV in memory. */
    fun bytes(pcm: Pcm): ByteArray {
        require(pcm.sampleRate == AudioFormat.SAMPLE_RATE && pcm.channels == AudioFormat.CHANNELS) {
            "resample to 24 kHz mono first"
        }
        val data = ByteBuffer.allocate(pcm.samples.size * AudioFormat.BYTES_PER_SAMPLE)
            .order(ByteOrder.LITTLE_ENDIAN)
        pcm.samples.forEach { data.putShort(it) }
        return header(data.capacity()) + data.array()
    }
}

/**
 * Reads a PCM16 WAV as an engine writes it: any sample rate and channel count, extra chunks
 * (LIST, fact) skipped, and a data size of 0 or 0xFFFFFFFF (written while streaming) read as "to
 * the end of the file".
 */
object WavReader {
    private const val CHUNK_HEADER = 8
    private const val RIFF_HEADER = 12
    private const val UNKNOWN_SIZE = 0xFFFFFFFFL
    private const val UINT = 0xFFFFFFFFL
    private const val PCM_FORMAT = 1
    private const val FORMAT_EXTENSIBLE = 0xFFFE
    private const val CHANNELS_AT = 2
    private const val RATE_AT = 4
    private const val BITS_AT = 14
    private const val TAG = 4
    private const val WAVE_AT = 8
    private const val USHORT = 0xFFFF
    private const val FMT_SIZE = 16

    fun read(file: File): Pcm {
        val bytes = file.readBytes()
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        check(bytes.size >= RIFF_HEADER && tag(bytes, 0) == "RIFF" && tag(bytes, WAVE_AT) == "WAVE") { "not a WAV" }
        var at = RIFF_HEADER
        var format: Format? = null
        while (at + CHUNK_HEADER <= bytes.size) {
            val size = b.getInt(at + TAG).toLong() and UINT
            val body = at + CHUNK_HEADER
            when (tag(bytes, at)) {
                "fmt " -> format = format(b, body, bytes.size)
                "data" -> return data(bytes, b, body, size, format ?: bad("data before fmt"))
            }
            // A size past the end would wrap round and loop for ever (audit PB-15).
            check(size <= bytes.size - body) { "chunk past the end" }
            at = body + size.toInt() + (size.toInt() and 1) // chunks are padded to even sizes
        }
        bad("no data chunk")
    }

    private class Format(val rate: Int, val channels: Int)

    private fun format(b: ByteBuffer, body: Int, length: Int): Format {
        check(body + FMT_SIZE <= length) { "short fmt chunk" }
        val code = b.getShort(body).toInt() and USHORT
        check(code == PCM_FORMAT || code == FORMAT_EXTENSIBLE) { "not PCM" }
        check(b.getShort(body + BITS_AT).toInt() == AudioFormat.BITS) { "not 16-bit" }
        return Format(b.getInt(body + RATE_AT), b.getShort(body + CHANNELS_AT).toInt())
    }

    /** A data size of 0 or 0xFFFFFFFF (written while streaming) means "to the end of the file". */
    private fun data(bytes: ByteArray, b: ByteBuffer, body: Int, size: Long, format: Format): Pcm {
        val streamed = size == 0L || size == UNKNOWN_SIZE
        val end = if (streamed) bytes.size else minOf(bytes.size.toLong(), body + size).toInt()
        val count = (end - body) / AudioFormat.BYTES_PER_SAMPLE
        val samples = ShortArray(count) { b.getShort(body + it * AudioFormat.BYTES_PER_SAMPLE) }
        return Pcm(format.rate, format.channels, samples)
    }

    /** Every malformed file is an IOException, which callers treat as a failed synthesis. */
    private inline fun check(ok: Boolean, reason: () -> String) {
        if (!ok) bad(reason())
    }

    private fun bad(reason: String): Nothing = throw IOException(reason)

    private fun tag(bytes: ByteArray, at: Int) = String(bytes, at, TAG, Charsets.US_ASCII)
}
