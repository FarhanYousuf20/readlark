// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Step 5 (§4.1, F06): makes a sentence speakable. Links say "link"; citation marks go; common
 * abbreviations, money, percentages, times, ordinals, years, units and numbers are spelled out by
 * our code, not left to the voice. Runs after sentence splitting so the abbreviation list can still
 * protect sentence ends; an abbreviation that ends its sentence keeps the full stop.
 */
internal object SpeechNormalizer {
    fun normalize(sentence: SourcedText): SourcedText =
        RULES.fold(sentence) { text, (regex, transform) -> text.replace(regex, transform) }.trim()

    private val RULES: List<Pair<Regex, (MatchResult) -> String>> = Links.rules + Citations.rules +
        Abbreviations.rules + Numbers.rules + listOf(
            portableRegex("""(?:^|(?<=\s))[•◦▪●■]\s*""") to { _ -> "" }, // list bullets are not read
            portableRegex("""\s{2,}""") to { _ -> " " },
        )
}

private object Links {
    // Possessive: giving back a closing mark can never let a space or the end follow, so backtracking
    // there only cost time on long runs of them (audit TX-02). Matches exactly what `*` did.
    private const val TAIL = """(?=[.,;:!?)\]"']*+(?:\s|$))"""
    val rules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        portableRegex("""(?i)\b(?:https?://|www\.)\S+?$TAIL""") to { _ -> "link" },
        portableRegex("""(?i)\b[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|org|net|edu|gov|io)(?:/\S*?)?$TAIL""") to
            { _ -> "link" },
    )
}

private object Citations {
    private const val NAME = """[A-Z][\p{L}'-]+"""
    private const val AUTHORS = """$NAME(?: et al\.| (?:and|&) $NAME)?"""
    private const val YEAR = """\d{4}[a-z]?"""
    private const val PAGES = """(?:, (?:p|pp)\. ?\d+(?:[-–]\d+)?)?"""

    val rules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        portableRegex("""\s?\[\d+(?:\s*[-–,]\s*\d+)*\]""") to { _ -> "" },
        portableRegex("""\s?\((?:see |e\.g\.,? )?$AUTHORS,? $YEAR$PAGES(?:; $AUTHORS,? $YEAR$PAGES)*\)""") to
            { _ -> "" },
    )
}

private object Abbreviations {
    private val PLAIN = listOf(
        """\be\.g\.""" to "for example", """\bi\.e\.""" to "that is", """\bvs\.""" to "versus",
        """\bcf\.""" to "compare", """\bet al\.""" to "et al",
        """\bapprox\.""" to "approximately", """\ba\.m\.""" to "A M", """\bp\.m\.""" to "P M",
        """\bDr\.(?= [A-Z])""" to "Doctor", """\bMr\.(?= [A-Z])""" to "Mister", """\bMrs\.(?= [A-Z])""" to "Missus",
        """\bMs\.(?= [A-Z])""" to "Miz", """\bProf\.(?= [A-Z])""" to "Professor",
        """\bFigs\.(?= ?\d)""" to "Figures", """\bFig\.(?= ?\d)""" to "Figure", """\bEq\.(?= ?\(?\d)""" to "Equation",
        """\bCh\.(?= ?\d)""" to "Chapter", """\bVol\.(?= ?\d)""" to "Volume", """\bNo\.(?= ?\d)""" to "number",
        """\bpp\.(?= ?\d)""" to "pages", """\bp\.(?= ?\d)""" to "page",
    )
    private val MONTHS = mapOf(
        "Jan" to "January", "Feb" to "February", "Mar" to "March", "Apr" to "April", "Jun" to "June",
        "Jul" to "July", "Aug" to "August", "Sep" to "September", "Sept" to "September", "Oct" to "October",
        "Nov" to "November", "Dec" to "December",
    )
    /** Only closing quotes or brackets after it: the abbreviation ends the sentence. */
    private const val SENTENCE_END = """(?=["')\]]*$)"""

    /**
     * Each abbreviation twice: at the end of the sentence it keeps the full stop. One that must be
     * followed by something ("Dr. Smith", "Fig. 3") can never end a sentence, so it has the plain rule
     * only: the end-of-sentence form could never match (audit TX-01).
     */
    val rules: List<Pair<Regex, (MatchResult) -> String>> = PLAIN.flatMap { (pattern, words) ->
        val plain = portableRegex(pattern) to { _: MatchResult -> words }
        if ("(?=" in pattern) {
            listOf(plain)
        } else {
            listOf(portableRegex(pattern + SENTENCE_END) to { _: MatchResult -> "$words." }, plain)
        }
    } + listOf(
        // "etc." stays inside its sentence (U01), but before a capital it still reads as a stop.
        portableRegex("""\betc\.(?= [A-Z])""") to { _ -> "et cetera." },
        portableRegex("""\b(Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sept|Sep|Oct|Nov|Dec)\.(?= ?\d)""") to { m ->
            MONTHS.getValue(m.groupValues[1])
        },
        portableRegex("""\betc\.$SENTENCE_END""") to { _ -> "et cetera." },
        portableRegex("""\betc\.""") to { _ -> "et cetera" },
    )
}

/** A named group's text, or "" if it did not take part in the match. */
private fun MatchResult.group(name: String): String = groups[name]?.value.orEmpty()

private object Numbers {
    private const val UNIT_WORDS = "km/h|km|kg|cm|mm|mg|ml|kHz|MHz|GHz|Hz|TB|GB|MB|KB|lbs|lb|ft|mph|°C|°F|m|g"
    private val UNITS = mapOf(
        "km/h" to "kilometers per hour", "km" to "kilometers", "kg" to "kilograms", "cm" to "centimeters",
        "mm" to "millimeters", "mg" to "milligrams", "ml" to "milliliters", "kHz" to "kilohertz",
        "MHz" to "megahertz", "GHz" to "gigahertz", "Hz" to "hertz", "TB" to "terabytes", "GB" to "gigabytes",
        "MB" to "megabytes", "KB" to "kilobytes", "lbs" to "pounds", "lb" to "pounds", "ft" to "feet",
        "mph" to "miles per hour", "°C" to "degrees Celsius", "°F" to "degrees Fahrenheit", "m" to "meters",
        "g" to "grams",
    )
    private val SINGULAR = mapOf(
        "kilometers" to "kilometer", "kilograms" to "kilogram", "centimeters" to "centimeter",
        "millimeters" to "millimeter", "milligrams" to "milligram", "milliliters" to "milliliter",
        "terabytes" to "terabyte", "gigabytes" to "gigabyte", "megabytes" to "megabyte", "kilobytes" to "kilobyte",
        "pounds" to "pound", "feet" to "foot", "meters" to "meter", "grams" to "gram",
        "degrees Celsius" to "degree Celsius", "degrees Fahrenheit" to "degree Fahrenheit",
    )
    private val CURRENCY = mapOf('$' to ("dollar" to "cent"), '£' to ("pound" to "penny"), '€' to ("euro" to "cent"))
    private const val YEAR = """(?:1[1-9]\d\d|20\d\d)"""
    private const val TEN = 10
    private const val MONEY =
        """(?<symbol>[$£€])(?<whole>\d{1,3}(?:,\d{3})+|\d+)(?:\.(?<cents>\d{1,2}))?""" +
            """(?: (?<scale>thousand|million|billion|trillion))?\b"""

    /** A whole number, comma-grouped ("1,204") or not; never a piece of a longer one ([NOT_INSIDE]). */
    private const val GROUPED = """\d{1,3}(?:,\d{3})+|\d+"""
    private const val WHOLE = """($GROUPED)"""
    private const val NOT_INSIDE = """(?<![\d,.])"""

    val rules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        // First, so the sign stays with its number whatever follows: "-10°C", "-50%", "-$5" (TX-07).
        portableRegex("""(?<![\w-])[-−](?=[$£€]?\d)""") to { _ -> "minus " },
        portableRegex(MONEY) to ::money,
        portableRegex("""$NOT_INSIDE$WHOLE(?:\.(\d+))? ?%""") to { m ->
            number(digits(m.groupValues[1]), m.groupValues[2]) + " percent"
        },
        portableRegex("""\b(\d{1,2}):(\d{2})\b""") to ::time,
        portableRegex("""$NOT_INSIDE\b$WHOLE(?:st|nd|rd|th)\b""") to
            { m -> NumberWords.ordinal(digits(m.groupValues[1])) },
        portableRegex("""$NOT_INSIDE\b$WHOLE ?– ?$WHOLE\b(?![,.]\d)""") to { m ->
            spoken(digits(m.groupValues[1])) + " to " + spoken(digits(m.groupValues[2]))
        },
        portableRegex("""\b($YEAR)-($YEAR)\b""") to
            { m -> spoken(m.groupValues[1]) + " to " + spoken(m.groupValues[2]) },
        portableRegex(
            """$NOT_INSIDE\b(?<whole>$GROUPED)(?:\.(?<fraction>\d+))? ?(?<unit>$UNIT_WORDS)(?![\p{L}\d])""",
        ) to
            ::measure,
        portableRegex("""\b((?:1[1-9]|20)\d0)s\b""") to { m -> decade(m.groupValues[1].toInt()) },
        portableRegex("""(?<![\d,.])\b($YEAR)\b(?!\d|,\d|\.\d)""") to
            { m -> NumberWords.year(m.groupValues[1].toInt()) },
        portableRegex("""$NOT_INSIDE\b$WHOLE\.(\d+)\b""") to { m ->
            NumberWords.decimal(digits(m.groupValues[1]), m.groupValues[2])
        },
        portableRegex("""\b\d{1,3}(?:,\d{3})+\b""") to { m -> NumberWords.cardinal(m.value.replace(",", "")) },
        portableRegex("""\b\d+\b""") to { m -> NumberWords.cardinal(m.value) },
    )

    /** Comma grouping is for the eye: "1,204" is read as 1204 (TX-08). */
    private fun digits(grouped: String) = grouped.replace(",", "")

    private fun number(whole: String, fraction: String) =
        if (fraction.isEmpty()) NumberWords.cardinal(whole) else NumberWords.decimal(whole, fraction)

    /** A year-shaped number reads as a year in a range ("1990–2000"); anything else as a number. */
    private fun spoken(digits: String) =
        if (YEAR_SHAPE.matches(digits)) NumberWords.year(digits.toInt()) else NumberWords.cardinal(digits)

    /** Compiled once, not for every number read (audit TX-16). */
    private val YEAR_SHAPE = portableRegex(YEAR)

    private fun money(m: MatchResult): String {
        val (unit, small) = CURRENCY.getValue(m.group("symbol")[0])
        val whole = m.group("whole").replace(",", "")
        val cents = m.group("cents")
        val scale = m.group("scale")
        if (scale.isNotEmpty()) return number(whole, cents.trimEnd('0')) + " $scale ${unit}s"
        val main = NumberWords.cardinal(whole) + " " + if (whole.trimStart('0') == "1") unit else plural(unit)
        val c = cents.padEnd(2, '0').toIntOrNull() ?: 0
        return if (c == 0) main else main + " and " + NumberWords.cardinal(c.toLong()) + " " +
            if (c == 1) small else plural(small)
    }

    /** "1980" → "nineteen eighties", "1900" → "nineteen hundreds". */
    private fun decade(year: Int): String {
        val words = NumberWords.year(year)
        return if (words.endsWith("y")) words.dropLast(1) + "ies" else words + "s"
    }

    private fun plural(word: String) = if (word == "penny") "pence" else word + "s"

    private fun time(m: MatchResult): String {
        val hour = NumberWords.cardinal(m.groupValues[1])
        val minutes = m.groupValues[2].toInt()
        return when {
            minutes == 0 -> "$hour o'clock"
            minutes < TEN -> "$hour oh " + NumberWords.cardinal(minutes.toLong())
            else -> hour + " " + NumberWords.cardinal(minutes.toLong())
        }
    }

    private fun measure(m: MatchResult): String {
        val whole = digits(m.group("whole"))
        val fraction = m.group("fraction")
        val unit = UNITS.getValue(m.group("unit"))
        val one = fraction.isEmpty() && whole.trimStart('0') == "1"
        return number(whole, fraction) + " " + if (one) SINGULAR[unit] ?: unit else unit
    }
}
