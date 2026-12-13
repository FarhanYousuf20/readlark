// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/** English number words (F06 step 5), with no locale API at all (I10). American style, no "and". */
internal object NumberWords {
    private val ONES = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val SCALES = listOf("", "thousand", "million", "billion", "trillion")
    private val IRREGULAR_ORDINALS = mapOf(
        "one" to "first", "two" to "second", "three" to "third", "five" to "fifth",
        "eight" to "eighth", "nine" to "ninth", "twelve" to "twelfth",
    )
    private const val TEN = 10
    private const val TWENTY = 20
    private const val HUNDRED = 100
    private const val THOUSAND = 1000L
    private const val MAX_DIGITS = 15
    private const val DECIMAL = 10

    /** 2000 to 2009 read as numbers: "two thousand five", not "twenty oh five". */
    private val NOUGHTIES = 2000..2009

    /** "1234" → "one thousand two hundred thirty-four"; longer than 15 digits reads digit by digit. */
    fun cardinal(digits: String): String {
        val trimmed = digits.trimStart('0').ifEmpty { "0" }
        return if (trimmed.length > MAX_DIGITS) digitByDigit(digits) else cardinal(trimmed.toLong())
    }

    fun cardinal(n: Long): String {
        if (n < THOUSAND) return belowThousand(n.toInt())
        val parts = mutableListOf<String>()
        var rest = n
        var scale = 0
        while (rest > 0) {
            val chunk = (rest % THOUSAND).toInt()
            if (chunk > 0) parts.add(0, (belowThousand(chunk) + " " + SCALES[scale]).trimEnd())
            rest /= THOUSAND
            scale++
        }
        return parts.joinToString(" ")
    }

    /** "21" → "twenty-first". */
    fun ordinal(digits: String): String {
        val words = cardinal(digits)
        val cut = maxOf(words.lastIndexOf(' '), words.lastIndexOf('-')) + 1
        val last = words.substring(cut)
        val ord = IRREGULAR_ORDINALS[last] ?: if (last.endsWith("y")) last.dropLast(1) + "ieth" else last + "th"
        return words.substring(0, cut) + ord
    }

    /** "1984" → "nineteen eighty-four", "1905" → "nineteen oh five", "2008" → "two thousand eight". */
    fun year(n: Int): String {
        val high = n / HUNDRED
        val low = n % HUNDRED
        return when {
            n in NOUGHTIES -> cardinal(n.toLong())
            low == 0 -> belowThousand(high) + " hundred"
            low < TEN -> belowThousand(high) + " oh " + ONES[low]
            else -> belowThousand(high) + " " + belowThousand(low)
        }
    }

    /** "3.14" → "three point one four". */
    fun decimal(whole: String, fraction: String): String = cardinal(whole) + " point " + digitByDigit(fraction)

    // Character.digit, not `- '0'`: Android's regex counts other scripts' digits as digits (audit TX-19).
    fun digitByDigit(digits: String): String =
        digits.filter(Char::isDigit).map { ONES[Character.digit(it, DECIMAL)] }.joinToString(" ")

    private fun belowThousand(n: Int): String {
        val hundreds = n / HUNDRED
        val rest = n % HUNDRED
        val tail = when {
            rest == 0 -> ""
            rest < TWENTY -> ONES[rest]
            rest % TEN == 0 -> TENS[rest / TEN]
            else -> TENS[rest / TEN] + "-" + ONES[rest % TEN]
        }
        return when {
            hundreds == 0 -> tail.ifEmpty { ONES[0] }
            tail.isEmpty() -> ONES[hundreds] + " hundred"
            else -> ONES[hundreds] + " hundred " + tail
        }
    }
}
