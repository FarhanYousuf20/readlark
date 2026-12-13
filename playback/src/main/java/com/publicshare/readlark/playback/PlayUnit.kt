// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentKeyInputs
import com.publicshare.readlark.segments.SegmentKeys
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.Synthesizer

/**
 * One sentence as the player and scheduler see it: what to say, what follows it, its segment key,
 * and where it starts in the PDF ([page], [charStart]: the resume anchor, §9).
 */
data class PlayUnit(
    val text: String,
    val pauseAfter: PauseAfter,
    val estPhonemes: Int,
    val key: SegmentKey,
    val page: Int,
    val charStart: Int,
    val paragraphId: Int,
)

/** Builds [PlayUnit]s for a document and voice (ARCHITECTURE §8.3 keys; v1 renders at band 1.0, §6.1). */
object PlayUnits {
    const val V1_BAND_TENTHS = 10

    fun of(
        docSha: String,
        units: List<SpeechUnit>,
        voice: Synthesizer,
        bandTenths: Int = V1_BAND_TENTHS,
    ): List<PlayUnit> = units.map { unit ->
        val anchor = unit.anchors.firstOrNull()
        PlayUnit(
            text = unit.text,
            pauseAfter = unit.pauseAfter,
            estPhonemes = unit.estPhonemes,
            key = keyOf(docSha, unit.text, voice, bandTenths),
            page = anchor?.page ?: 0,
            charStart = anchor?.charStart ?: 0,
            paragraphId = unit.paragraphId,
        )
    }

    /**
     * Every unit of [units] as [voice] would say it, worked out ahead (two SHA-256 each), so the re-key
     * under the scheduler's lock only picks; a unit appended meanwhile is keyed when it is reached.
     */
    fun rekeyedAll(docSha: String, units: List<PlayUnit>, voice: Synthesizer): List<PlayUnit> =
        units.map { rekeyed(docSha, it, voice) }

    /** [unit] as [voice] would say it: the same sentence, the new voice's segment (§8.3, §11.5). */
    fun rekeyed(docSha: String, unit: PlayUnit, voice: Synthesizer, bandTenths: Int = V1_BAND_TENTHS): PlayUnit =
        unit.copy(key = keyOf(docSha, unit.text, voice, bandTenths))

    private fun keyOf(docSha: String, text: String, voice: Synthesizer, bandTenths: Int): SegmentKey {
        val inputs = SegmentKeyInputs(
            docSha = docSha,
            normalizedTextHash = SegmentKeys.textHash(text),
            voiceId = voice.engineId.value,
            renderBandTenths = bandTenths,
            modelFingerprint = voice.modelFingerprint,
            pipelineVersion = PIPELINE_VERSION,
            renderVersion = AudioFormat.RENDER_VERSION,
        )
        return SegmentKey(SegmentKeys.key(inputs))
    }
}
