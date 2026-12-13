// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/** Estimated phonemes from character counts (§4.6): letters and digits times a constant [A]. */
object Phonemes {
    private const val TENTHS = 10

    fun estimate(text: CharSequence): Int = fromLetters(text.count { it.isLetterOrDigit() })

    internal fun fromLetters(letters: Int): Int =
        (letters * TextTuning.PHONEMES_PER_LETTER_TENTHS + TENTHS - 1) / TENTHS
}

/**
 * Step 7 (§4.1, F06): splits a sentence longer than [TextTuning.TARGET_PHONEMES] at its best clause
 * boundary, so no unit passes [TextTuning.MAX_PHONEMES] (U05, F06-AT06), and merges very short
 * sentences with a neighbour in the same paragraph.
 */
internal object UnitSplitter {
    private val CONJUNCTIONS = setOf(
        "which", "and", "but", "or", "so", "because", "while", "although", "who", "where", "when", "whereas",
    )
    private const val RANK_CLAUSE = 1
    private const val RANK_COMMA_CONJUNCTION = 2
    private const val RANK_COMMA = 3
    private const val RANK_CONJUNCTION = 4
    private const val RANK_SPACE = 5

    fun split(sentence: SourcedText): List<SourcedText> {
        val out = mutableListOf<SourcedText>()
        var rest = sentence
        while (Phonemes.estimate(rest.text) > TextTuning.TARGET_PHONEMES) {
            val at = bestBoundary(rest.text) ?: break
            out += rest.substring(0, at).trim()
            rest = rest.substring(at, rest.length).trim()
        }
        out += rest
        return out
    }

    /** Where to cut [text], or null to leave it whole (it fits under the hard limit). */
    private fun bestBoundary(text: String): Int? {
        val letters = IntArray(text.length + 1)
        text.forEachIndexed { i, c -> letters[i + 1] = letters[i] + if (c.isLetterOrDigit()) 1 else 0 }
        val total = Phonemes.fromLetters(letters[text.length])
        val pieces = (total + TextTuning.TARGET_PHONEMES - 1) / TextTuning.TARGET_PHONEMES
        val ideal = total / pieces
        var best: Int? = null
        var bestScore = Long.MAX_VALUE
        var b = 1
        while (b < text.length && Phonemes.fromLetters(letters[b]) <= TextTuning.MAX_PHONEMES) {
            val left = Phonemes.fromLetters(letters[b])
            val right = total - left
            // A bare space is a cut only when the sentence must be cut: F06 splits at clause boundaries.
            val rank = rank(text, b)?.takeIf { it != RANK_SPACE.toLong() || total > TextTuning.MAX_PHONEMES }
            if (rank != null && left >= TextTuning.MIN_PART_PHONEMES && right >= TextTuning.MIN_PART_PHONEMES) {
                val score = rank * SCORE_RANK + kotlin.math.abs(left - ideal)
                if (score < bestScore) {
                    bestScore = score
                    best = b
                }
            }
            b++
        }
        return best ?: if (total <= TextTuning.MAX_PHONEMES) null else hardCut(text, letters)
    }

    /** The last space that keeps the left part under the limit, or a cut inside one huge word. */
    private fun hardCut(text: String, letters: IntArray): Int {
        var cut = 1
        for (b in 1 until text.length) {
            if (Phonemes.fromLetters(letters[b]) > TextTuning.MAX_PHONEMES) break
            if (text[b] == ' ' || cut == b - 1 && text[cut] != ' ') cut = b
        }
        // Never between the two halves of one character (an emoji, a rare letter) (audit TX-15).
        return if (cut > 1 && text[cut].isLowSurrogate()) cut - 1 else cut
    }

    /** How good a cut before [b] is; null if it is not between words. */
    private fun rank(text: String, b: Int): Long? {
        if (text[b] != ' ') return null
        val before = text[b - 1]
        var e = b + 1
        while (e < text.length && text[e].isLetter()) e++
        val nextWord = text.substring(b + 1, e) // only the word, not the rest of the sentence (audit TX-03)
        val conjunction = nextWord in CONJUNCTIONS
        return when {
            before == ';' || before == ':' || before == '—' -> RANK_CLAUSE
            before == ',' && conjunction -> RANK_COMMA_CONJUNCTION
            before == ',' -> RANK_COMMA
            conjunction -> RANK_CONJUNCTION
            else -> RANK_SPACE
        }.toLong()
    }

    /** Merges units under [TextTuning.SHORT_UNIT_PHONEMES] into the next (or the last into the previous). */
    fun mergeShort(units: List<SourcedText>): List<SourcedText> {
        val out = mutableListOf<SourcedText>()
        var pending: SourcedText? = null
        for (unit in units) {
            val held = pending
            pending = when {
                held == null -> unit
                Phonemes.estimate(held.text) < TextTuning.SHORT_UNIT_PHONEMES && fits(held, unit) -> concat(held, unit)
                else -> {
                    out += held
                    unit
                }
            }
        }
        val last = pending ?: return out
        val prev = out.lastOrNull()
        if (prev != null && Phonemes.estimate(last.text) < TextTuning.SHORT_UNIT_PHONEMES && fits(prev, last)) {
            out[out.size - 1] = concat(prev, last)
        } else {
            out += last
        }
        return out
    }

    private fun fits(a: SourcedText, b: SourcedText) =
        Phonemes.estimate(a.text) + Phonemes.estimate(b.text) <= TextTuning.TARGET_PHONEMES

    private fun concat(a: SourcedText, b: SourcedText): SourcedText {
        val out = SourcedBuilder()
        out.append(a)
        out.appendInserted(" ")
        out.append(b)
        return out.build()
    }

    private const val SCORE_RANK = 1000L
}
