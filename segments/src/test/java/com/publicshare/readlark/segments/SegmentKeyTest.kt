// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * F06-AT07 and U09 (I12): changing any key input changes the key; nothing else does. A property
 * test over random inputs, each field changed alone.
 */
class SegmentKeyTest {
    private val random = Random(SEED)

    private fun word() = List(random.nextInt(0, MAX_LEN)) { ALPHABET.random(random) }.joinToString("")

    private fun inputs() = SegmentKeyInputs(
        docSha = word(),
        normalizedTextHash = SegmentKeys.textHash(word()),
        voiceId = word(),
        renderBandTenths = random.nextInt(BAND_MIN, BAND_MAX),
        modelFingerprint = word(),
        pipelineVersion = random.nextInt(1, VERSIONS),
        renderVersion = random.nextInt(1, VERSIONS),
    )

    private val changes: List<Pair<String, (SegmentKeyInputs) -> SegmentKeyInputs>> = listOf(
        "docSha" to { it.copy(docSha = it.docSha + "x") },
        "text" to { it.copy(normalizedTextHash = SegmentKeys.textHash(it.normalizedTextHash)) },
        "voice" to { it.copy(voiceId = it.voiceId + "x") },
        "band" to { it.copy(renderBandTenths = it.renderBandTenths + 1) },
        "model" to { it.copy(modelFingerprint = it.modelFingerprint + "x") },
        "pipeline" to { it.copy(pipelineVersion = it.pipelineVersion + 1) },
        "render" to { it.copy(renderVersion = it.renderVersion + 1) },
    )

    @Test fun everyInputChangesTheKey() = repeat(RUNS) {
        val base = inputs()
        val key = SegmentKeys.key(base)
        changes.forEach { (name, change) -> assertNotEquals(key, SegmentKeys.key(change(base)), "$name in $base") }
    }

    @Test fun equalInputsGiveEqualKeys() = repeat(RUNS) {
        val base = inputs()
        assertEquals(SegmentKeys.key(base), SegmentKeys.key(base.copy()))
    }

    @Test fun fieldBoundariesAreNotAmbiguous() {
        val a = SegmentKeyInputs("ab", "c", "v", 10, "m", 1, 1)
        val b = SegmentKeyInputs("a", "bc", "v", 10, "m", 1, 1)
        assertNotEquals(SegmentKeys.key(a), SegmentKeys.key(b))
    }

    @Test fun keysAreLowercaseHexSha256() {
        val key = SegmentKeys.key(inputs())
        assertEquals(KEY_LENGTH, key.length)
        assert(key.all { it in "0123456789abcdef" })
    }

    private companion object {
        const val SEED = 12
        const val RUNS = 300
        const val MAX_LEN = 12
        const val BAND_MIN = 5
        const val BAND_MAX = 30
        const val VERSIONS = 50
        const val KEY_LENGTH = 64
        const val ALPHABET = "abé \u0000"
    }
}
