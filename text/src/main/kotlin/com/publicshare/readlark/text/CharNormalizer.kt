// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.text.Normalizer

/**
 * Step 2 (§4.1): Unicode NFKC right after extraction, done one base character plus its combining
 * marks at a time so every output character keeps its place in the page text. Also: curly quotes
 * become ASCII (F06 edge cases), Unicode hyphens become "-", invisible characters go, other scripts'
 * digits become 0 to 9, and
 * superscript digits are footnote markers, so they are dropped (², ³ after a unit say "squared",
 * "cubed").
 */
internal object CharNormalizer {
    fun line(raw: String, page: Int, offset: Int): SourcedText {
        val out = SourcedBuilder()
        var i = 0
        while (i < raw.length) {
            var j = i + Character.charCount(raw.codePointAt(i))
            while (j < raw.length && isMark(raw.codePointAt(j))) j += Character.charCount(raw.codePointAt(j))
            out.appendSpan(replacement(raw.substring(i, j), out.text), page, offset + i, offset + j)
            i = j
        }
        return out.build()
    }

    // Audit TX-10: printable ASCII is its own NFKC form; most of an English book skips the normalizer.
    private fun replacement(group: String, before: CharSequence): String =
        if (group.length == 1 && group[0] in ASCII_PRINTABLE) group else special(group, before)

    private fun special(group: String, before: CharSequence): String {
        val c = group[0]
        return when {
            c in SINGLE_QUOTES -> "'"
            c in DOUBLE_QUOTES -> "\""
            c in HYPHENS -> "-"
            c == '\t' -> " "
            c in INVISIBLE || Character.isISOControl(c) -> ""
            c == SUPER_TWO && UNIT_BEFORE.containsMatchIn(before) -> " squared"
            c == SUPER_THREE && UNIT_BEFORE.containsMatchIn(before) -> " cubed"
            c in SUPERSCRIPT_DIGITS -> ""
            isOtherDigit(group) -> ('0' + Character.digit(group.codePointAt(0), DECIMAL)).toString()
            else -> Normalizer.normalize(group, Normalizer.Form.NFKC)
        }
    }

    /**
     * A decimal digit of another script (Arabic-Indic ٣, Devanagari ३, fullwidth ３): read as its number,
     * the same on every phone (owner, 12 Dec 2026). Its combining marks, if any, are dropped with it.
     */
    private fun isOtherDigit(group: String): Boolean {
        val codePoint = group.codePointAt(0)
        return Character.getType(codePoint) == Character.DECIMAL_DIGIT_NUMBER.toInt() && codePoint !in ASCII_DIGITS
    }

    private fun isMark(codePoint: Int): Boolean = when (Character.getType(codePoint).toByte()) {
        Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true
        else -> false
    }

    private const val DECIMAL = 10
    private val ASCII_PRINTABLE = ' '..'~'
    private val ASCII_DIGITS = '0'.code..'9'.code
    private const val SINGLE_QUOTES = "‘’‚‛′"
    private const val DOUBLE_QUOTES = "“”„‟″"
    private const val HYPHENS = "‐‑"
    private const val INVISIBLE = "​‌‍⁠﻿"
    private const val SUPER_TWO = '²'
    private const val SUPER_THREE = '³'
    private const val SUPERSCRIPT_DIGITS = "¹²³⁰⁴⁵⁶⁷⁸⁹"
    private val UNIT_BEFORE = portableRegex("""(?:^|[\s\d])(?:m|cm|mm|km|ft|in)$""")
}
