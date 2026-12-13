// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** U25 (ARCHITECTURE §5.5): the 24 kHz mono header is exact; resampling round-trips within a fixed bound. */
class WavAndResamplerTest {
    @TempDir lateinit var dir: File

    @Test fun theHeaderIsTheCanonical24kMonoPcm16Golden() {
        val golden = "52494646" + "e8030000" + "57415645" + "666d7420" + "10000000" + "0100" + "0100" +
            "c05d0000" + "80bb0000" + "0200" + "1000" + "64617461" + "c4030000"
        assertEquals(golden, WavWriter.header(DATA_BYTES).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) })
    }

    @Test fun writtenFilesReadBackSampleForSample() {
        val pcm = Pcm(AudioFormat.SAMPLE_RATE, 1, ShortArray(SAMPLES) { (it * 7 % 2000 - 1000).toShort() })
        val file = File(dir, "a.wav").also { WavWriter.write(it, pcm) }
        assertEquals(WavWriter.HEADER_BYTES + SAMPLES * 2L, file.length())
        val back = WavReader.read(file)
        assertEquals(AudioFormat.SAMPLE_RATE, back.sampleRate)
        assertEquals(1, back.channels)
        assertArrayEquals(pcm.samples, back.samples)
    }

    @Test fun engineFilesWithExtraChunksAndStreamingSizesAreRead() {
        val samples = shortArrayOf(1, -2, 3, -4)
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            .apply { samples.forEach { putShort(it) } }.array()
        val fmt = WavWriter.header(0, sampleRate = ENGINE_RATE).copyOfRange(12, 36) // "fmt " chunk
        val list = "LIST".toByteArray() + le32(5) + "abcde".toByteArray() + byteArrayOf(0) // odd size: padded
        val riff = "RIFF".toByteArray() + le32(0) + "WAVE".toByteArray()
        val bytes = riff + list + fmt + "data".toByteArray() + le32(0) + data
        val file = File(dir, "engine.wav").apply { writeBytes(bytes) }
        val pcm = WavReader.read(file)
        assertEquals(ENGINE_RATE, pcm.sampleRate)
        assertArrayEquals(samples, pcm.samples)
    }

    @Test fun stereoIsAveragedToMono() {
        val stereo = Pcm(AudioFormat.SAMPLE_RATE, 2, shortArrayOf(100, 300, -50, 50))
        assertArrayEquals(shortArrayOf(200, 0), Resampler.downmix(stereo).samples)
    }

    @Test fun theRoundTripStaysWithinTheBound() {
        listOf(22_050, 16_000, 44_100, 48_000).forEach { rate ->
            val original = tone(AudioFormat.SAMPLE_RATE, TONE_HZ)
            val there = Resampler.resample(original, rate)
            val back = Resampler.resample(there, AudioFormat.SAMPLE_RATE)
            val error = rmsError(original.samples, back.samples)
            assertTrue(error < ROUND_TRIP_BOUND, "24 kHz -> $rate -> 24 kHz: RMS error $error")
        }
    }

    @Test fun anEngineAt22050HzBecomes24kHzWithTheSameDuration() {
        val engine = tone(ENGINE_RATE, TONE_HZ)
        val out = Resampler.toOutputFormat(engine)
        assertEquals(AudioFormat.SAMPLE_RATE, out.sampleRate)
        assertTrue(abs(out.durationUs - engine.durationUs) < ONE_SAMPLE_US * 2)
        assertTrue(rmsError(tone(AudioFormat.SAMPLE_RATE, TONE_HZ).samples, out.samples) < ROUND_TRIP_BOUND)
    }

    @Test fun goingDownDoesNotAlias() {
        val high = tone(HIGH_RATE, ABOVE_NYQUIST_HZ) // 15 kHz cannot exist at 24 kHz
        val out = Resampler.resample(high, AudioFormat.SAMPLE_RATE)
        val middle = out.samples.copyOfRange(EDGE, out.samples.size - EDGE)
        assertTrue(rms(middle) < AMPLITUDE * ALIAS_BOUND, "alias RMS ${rms(middle)}")
    }

    @Test fun aConstantStaysConstant() {
        val dc = Pcm(ENGINE_RATE, 1, ShortArray(SAMPLES) { DC })
        assertTrue(Resampler.resample(dc, AudioFormat.SAMPLE_RATE).samples.all { abs(it - DC) <= 1 })
    }

    private fun tone(rate: Int, hz: Double) =
        Pcm(rate, 1, ShortArray(rate / 2) { (AMPLITUDE * sin(2 * PI * hz * it / rate)).roundToInt().toShort() })

    /** RMS difference over the overlap, leaving out the edges where the filter runs out of input. */
    private fun rmsError(a: ShortArray, b: ShortArray): Double {
        val n = minOf(a.size, b.size)
        val diff = ShortArray(n - 2 * EDGE) { (a[it + EDGE] - b[it + EDGE]).toShort() }
        return rms(diff) / AMPLITUDE
    }

    private fun rms(s: ShortArray) = sqrt(s.sumOf { it.toDouble() * it } / s.size)

    private fun le32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private companion object {
        const val DATA_BYTES = 964
        const val SAMPLES = 1_000
        const val ENGINE_RATE = 22_050
        const val HIGH_RATE = 48_000
        const val TONE_HZ = 440.0
        const val ABOVE_NYQUIST_HZ = 15_000.0
        const val AMPLITUDE = 10_000.0
        const val DC: Short = 1234
        const val EDGE = 200
        const val ONE_SAMPLE_US = 1_000_000L / AudioFormat.SAMPLE_RATE

        /** U25's fixed bound: under 1% of full scale, RMS, for a 440 Hz tone (speech fundamentals live here). */
        const val ROUND_TRIP_BOUND = 0.01

        /** A tone above the new Nyquist must come out at under 3% of its level. */
        const val ALIAS_BOUND = 0.03
    }
}
