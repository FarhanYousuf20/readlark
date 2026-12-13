// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** U05 and F06-AT06: no unit passes 124 estimated phonemes; long sentences split at clause boundaries. */
class UnitSplitterTest {
    private val vocabulary = listOf(
        "the", "keeper", "lighthouse", "climbed", "slowly", "storm", "lens", "and", "which", "but", "salt",
        "extraordinarily", "notwithstanding", "island", "a", "of", "harbour", "museum", "because", "notebook",
    )
    private val punctuation = listOf("", "", "", "", ",", ";", ":")

    @Test fun noUnitIsLongerThanTheLimit() {
        val random = Random(SEED)
        repeat(RUNS) { run ->
            val words = List(random.nextInt(1, MAX_WORDS)) { vocabulary.random(random) + punctuation.random(random) }
            val text = words.joinToString(" ").trimEnd(',', ';', ':') + "."
            val units = TextPipeline().processPaste(text).units
            units.forEach {
                assertTrue(it.estPhonemes <= TextTuning.MAX_PHONEMES, "run $run: ${it.estPhonemes} ${it.text}")
            }
            assertEquals(squash(text), squash(units.joinToString(" ") { it.text }), "run $run lost words")
        }
    }

    @Test fun aSingleHugeWordIsCutHard() {
        val units = TextPipeline().processPaste("x".repeat(LONG_WORD) + ".").units
        assertTrue(units.size > 1)
        units.forEach { assertTrue(it.estPhonemes <= TextTuning.MAX_PHONEMES) }
    }

    @Test fun prefersTheSemicolonToABareSpace() {
        val left = "The keeper wound the clockwork and trimmed the wick before the evening ships came by"
        val right = "the boy watched from the gallery and counted the lights along the far dark coast"
        val units = TextPipeline().processPaste("$left; $right.").units.map { it.text }
        assertEquals(listOf("$left;", "$right."), units)
    }

    @Test fun aSentenceJustOverTheTargetStaysWholeWithoutAGoodCut() {
        val text = "Extraordinarily notwithstanding lighthouses extraordinarily notwithstanding lighthouse " +
            "museum extraordinarily notwithstanding."
        val est = Phonemes.estimate(text)
        assertTrue(est in (TextTuning.TARGET_PHONEMES + 1)..TextTuning.MAX_PHONEMES, "est $est")
        assertEquals(1, TextPipeline().processPaste(text).units.size)
    }

    @Test fun veryShortSentencesMergeWithTheNext() {
        val units = TextPipeline().processPaste("Yes. The keeper climbed the stairs to the lamp.").units
        assertEquals(listOf("Yes. The keeper climbed the stairs to the lamp."), units.map { it.text })
    }

    private fun squash(s: String) = s.filter { it.isLetter() }

    private companion object {
        const val SEED = 20261204
        const val RUNS = 500
        const val MAX_WORDS = 120
        const val LONG_WORD = 400
    }
}
