// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Every regular expression in `:text` is built here, so a phone reads exactly what the JVM's golden
 * tests check (owner, 12 Dec 2026). Android's engine (ICU) takes `\d`, `\w`, `\s` and `\b` as Unicode
 * classes: a device run found `\d` matching Arabic-Indic and Devanagari digits, `\w` matching "é" and
 * `\s` the no-break space, while the JVM takes them as ASCII. [portableRegex] spells each one out as
 * the JVM's ASCII class before compiling, so both engines run the same pattern.
 *
 * Supported: `\d \w \s \b`, and `\D \W \S` outside a character class. Anything else that differs by
 * engine (`\B`, a negated class inside a class) is refused, so it cannot slip in unnoticed.
 */
internal fun portableRegex(pattern: String): Regex = Regex(PortableRegex.rewrite(pattern))

internal object PortableRegex {
    private const val DIGIT = "0-9"
    private const val WORD = "A-Za-z0-9_"
    private const val SPACE = " \\t\\n\\x0B\\f\\r"
    private const val BOUNDARY = "(?:(?<=[$WORD])(?![$WORD])|(?<![$WORD])(?=[$WORD]))"

    private val OUTSIDE = mapOf(
        'd' to "[$DIGIT]", 'D' to "[^$DIGIT]",
        'w' to "[$WORD]", 'W' to "[^$WORD]",
        's' to "[$SPACE]", 'S' to "[^$SPACE]",
        'b' to BOUNDARY,
    )
    private val INSIDE = mapOf('d' to DIGIT, 'w' to WORD, 's' to SPACE)

    /** [pattern] with every engine-dependent class written out as ASCII. */
    fun rewrite(pattern: String): String {
        val out = StringBuilder(pattern.length)
        var depth = 0 // inside a character class when above 0
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' && i + 1 < pattern.length -> {
                    val next = pattern[i + 1]
                    out.append(escape(next, depth > 0))
                    i += 2
                    continue
                }
                c == '[' -> depth++
                c == ']' && depth > 0 -> depth--
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private fun escape(next: Char, inClass: Boolean): String {
        val table = if (inClass) INSIDE else OUTSIDE
        table[next]?.let { return it }
        require(next != 'B' && !(inClass && next in "DWS")) {
            "\\$next reads differently on Android and the JVM; write the characters out"
        }
        return "\\$next"
    }
}
