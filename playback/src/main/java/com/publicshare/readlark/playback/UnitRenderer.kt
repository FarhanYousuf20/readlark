// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.CancellationException
import com.publicshare.readlark.segments.index.IncompleteSegmentException
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.SpaceResult
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.tts.api.WavReader
import com.publicshare.readlark.tts.api.WavWriter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException

/** How one unit's render ended. */
enum class Render { DONE, FAILED, NO_ROOM }

/**
 * Renders one unit into the store (ARCHITECTURE §5.5, §8.2): the free-space check (F09), the
 * voice at the 1.0 band (§6.1), pacing, the temp file beside its final place, then the atomic
 * commit (I2). It measures R on every unit it finishes (§5.1). Nothing it does is logged.
 */
class UnitRenderer(
    private val docSha: String,
    private val store: SegmentStore,
    private val synth: Synthesizer,
    private val now: () -> Long,
    private val onSpace: (SpaceResult) -> Unit,
) {
    private val _rEwma = MutableStateFlow(R_START)

    /** R: rendered seconds per wall second, smoothed (§5.1). */
    val rEwma: StateFlow<Double> = _rEwma

    /** How many units R has been measured on. */
    @Volatile var samples = 0
        private set

    suspend fun render(unit: PlayUnit): Render {
        val space = store.reserve(ESTIMATED_SEGMENT_BYTES)
        if (space != SpaceResult.Ok) onSpace(space)
        return if (space == SpaceResult.Full) Render.NO_ROOM else write(unit)
    }

    // An unreadable or unwritable file, or a failing index database, is a failed unit, retried; no text is logged.
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private suspend fun write(unit: PlayUnit): Render {
        store.markPending(unit.key)
        val tmp = store.tempFile(unit.key, docSha)
        // Ends in .tmp too, so the store's start-up sweep removes it after a crash (§8.2).
        val raw = File(tmp.parentFile, tmp.name.removeSuffix(TMP) + RAW)
        val started = now()
        return try {
            when (synth.synthesize(unit.text, BAND, raw)) {
                is SynthResult.Ok -> {
                    val paced = Pacing.apply(WavReader.read(raw), unit.pauseAfter)
                    WavWriter.write(tmp, paced)
                    store.commit(tmp, unit.key, SegmentMeta(docSha, paced.durationUs, 0, synth.engineId.value))
                    // R counts what plays: the engine's trimmed silence is not listening time (owner's phone,
                    // 12 Dec 2026: Kokoro's raw length gave R 0.93 while audio was made at about 0.75).
                    measure(paced.durationUs / MICROS_PER_MS, now() - started)
                    Render.DONE
                }
                is SynthResult.Failed -> Render.FAILED
            }
        } catch (e: IOException) {
            Render.FAILED
        } catch (e: IncompleteSegmentException) {
            Render.FAILED // the store deleted it (I2); the unit is asked for again, never a crash
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            // The segment index's database full or failing (SQLiteFull, DiskIO), an engine's own error:
            // a failed unit, retried, never the process (crash and ANR audit, 9 Dec 2026).
            Render.FAILED
        } finally {
            raw.delete()
            // A failed or cancelled unit leaves no half-written file until the next start (audit PB-16);
            // after a commit the file has moved and this finds nothing.
            tmp.delete()
        }
    }

    private fun measure(audioMs: Long, wallMs: Long) {
        if (wallMs <= 0) return
        val r = audioMs.toDouble() / wallMs
        // The first measurement replaces the starting guess; then the moving average (§5.1).
        _rEwma.value = if (samples == 0) r else _rEwma.value * (1 - EWMA) + r * EWMA
        samples++
    }

    companion object {
        /** v1 renders at the 1.0 band only (§6.1). */
        const val BAND = 1.0f

        private const val MICROS_PER_MS = 1_000L

        /** [A, new] Weight of each new measurement in R's moving average. */
        const val EWMA = 0.3

        /** [A, new] R before anything is measured. */
        const val R_START = 1.0

        /** About 10 s of 24 kHz mono PCM16, for the free-space check (F09). */
        const val ESTIMATED_SEGMENT_BYTES = 480_000L

        private const val TMP = ".tmp"
        private const val RAW = ".voice.tmp"
    }
}
