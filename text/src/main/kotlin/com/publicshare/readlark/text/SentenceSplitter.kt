// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Step 6 (§4.5): the rule-based English sentence splitter. A sentence ends at ".", "!" or "?"
 * (plus closing quotes or brackets) followed by a space and a capital, digit or opening quote.
 * Never after a protected abbreviation (Dr., Fig., e.g., U.S.), an initial ("J."), or an ellipsis
 * (U01). Decimals never qualify because no space follows their point. Deterministic: no ICU (§4.5).
 */
internal object SentenceSplitter {
    /** The sentences of [text], as ranges `start until end`, trimmed, in order. */
    fun split(text: String): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var start = 0
        var i = 0
        while (i < text.length) {
            if (text[i] !in ENDERS) {
                i++
                continue
            }
            val stop = text.skip(i) { it in ENDERS }
            val end = text.skip(stop) { it in CLOSERS }
            val next = text.skip(end) { it.isWhitespace() }
            if (endsHere(text, i, stop, end, next)) {
                out += start until end
                start = next
            }
            i = end
        }
        if (start < text.length) out += start until text.length
        return out.map(text::trimmed).filterNot { it.isEmpty() }
    }

    /** A stop from [from] until [stop], closers until [end], then a space and a sentence start at [next]. */
    private fun endsHere(text: String, from: Int, stop: Int, end: Int, next: Int): Boolean {
        val spaced = next > end && next < text.length
        return spaced && startsSentence(text, next) && !isProtected(text, from, stop)
    }

    /**
     * A capital or a digit after any openers (`"'Hello`, owner 13 Dec 2026, audit TX-18), or a currency
     * or minus sign before a digit (`$50 was spent`, `-3 degrees`).
     */
    private fun startsSentence(text: String, at: Int): Boolean {
        var i = at
        while (i < text.length && text[i] in OPENERS) i++
        val first = text.getOrNull(i) ?: return false
        val signedNumber = first in SIGNS && text.getOrNull(i + 1)?.isDigit() == true
        return first.isUpperCase() || first.isDigit() || signedNumber
    }

    /** True if the stop at [from] until [to] does not end a sentence. */
    private fun isProtected(text: String, from: Int, to: Int): Boolean {
        val cluster = text.substring(from, to)
        val ellipsis = cluster.length > 1 && cluster.all { it == '.' }
        return ellipsis || cluster == "." && isAbbreviation(tokenBefore(text, from))
    }

    private fun tokenBefore(text: String, at: Int): String {
        var s = at
        while (s > 0 && !text[s - 1].isWhitespace()) s--
        return text.substring(s, at).trimStart { it in OPENERS }
    }

    /** A listed abbreviation, a dotted form (U.S), or an initial (J). */
    private fun isAbbreviation(token: String): Boolean =
        token in ABBREVIATIONS || DOTTED.matches(token) || (token.length == 1 && token[0].isUpperCase())

    private const val ENDERS = ".!?"
    private const val CLOSERS = "\"')]}"
    private const val OPENERS = "\"'(["
    private const val SIGNS = "$£€-−"

    /** Dotted forms: e.g, i.e, U.S, a.m (the final dot is the stop being tested). */
    private val DOTTED = portableRegex("""(?:[A-Za-z]\.)+[A-Za-z]""")

    /** F06 step 6 and U01: never the end of a sentence. */
    val ABBREVIATIONS = setOf(
        "Dr", "Mr", "Mrs", "Ms", "Prof", "Sr", "Jr", "St", "Mt", "Gen", "Col", "Lt", "Sgt", "Capt", "Rev", "Hon",
        "Fig", "Figs", "Eq", "Eqs", "No", "Nos", "Vol", "Vols", "Ch", "Chap", "Sec", "p", "pp", "vs", "etc", "cf",
        "al", "approx", "ed", "eds", "Inc", "Ltd", "Co", "Corp", "Ave",
        "Jan", "Feb", "Mar", "Apr", "Jun", "Jul", "Aug", "Sep", "Sept", "Oct", "Nov", "Dec",
    )
}

/** The first index from [from] where [test] fails. */
private inline fun String.skip(from: Int, test: (Char) -> Boolean): Int {
    var i = from
    while (i < length && test(this[i])) i++
    return i
}

/** [range] without leading and trailing whitespace. */
private fun String.trimmed(range: IntRange): IntRange {
    var from = range.first
    var to = range.last + 1
    while (from < to && this[from].isWhitespace()) from++
    while (to > from && this[to - 1].isWhitespace()) to--
    return from until to
}
