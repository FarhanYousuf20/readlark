// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/** Where a unit's words are on the page: [charStart, charEnd) in that page's extracted text (§4.2). */
data class Anchor(val page: Int, val charStart: Int, val charEnd: Int)

/**
 * Derived text that remembers, for every character, the page and range of extracted text it came
 * from. Every pipeline step works on it, so a spoken unit can always point back at the PDF (§4.2).
 * A character our code inserts (a space, an expansion) has the span of what it replaced or follows.
 */
class SourcedText internal constructor(
    val text: String,
    private val pages: IntArray,
    private val starts: IntArray,
    private val ends: IntArray,
) {
    val length: Int get() = text.length

    fun isEmpty(): Boolean = text.isEmpty()

    fun substring(from: Int, to: Int): SourcedText = SourcedText(
        text.substring(from, to),
        pages.copyOfRange(from, to),
        starts.copyOfRange(from, to),
        ends.copyOfRange(from, to),
    )

    fun trim(): SourcedText {
        var from = 0
        var to = length
        while (from < to && text[from].isWhitespace()) from++
        while (to > from && text[to - 1].isWhitespace()) to--
        return if (from == 0 && to == length) this else substring(from, to)
    }

    /**
     * Replaces every match of [regex] with [transform]'s result. The new characters take the
     * match's span; a deletion widens the character before it, so anchors stay unbroken.
     */
    fun replace(regex: Regex, transform: (MatchResult) -> String): SourcedText {
        // Most of the 60-odd rules find nothing in a sentence: no copy then (audit TX-01).
        val first = regex.find(text) ?: return this
        val out = SourcedBuilder()
        var at = 0
        for (match in generateSequence(first) { it.next() }) {
            if (match.range.isEmpty()) continue // an empty match replaces nothing (audit TX-09)
            out.append(this, at, match.range.first)
            val end = match.range.last + 1
            val page = pages[match.range.first]
            var start = starts[match.range.first]
            var stop = ends[match.range.first]
            for (i in match.range) {
                if (pages[i] == page) {
                    start = minOf(start, starts[i])
                    stop = maxOf(stop, ends[i])
                }
            }
            out.appendSpan(transform(match), page, start, stop)
            at = end
        }
        out.append(this, at, length)
        return out.build()
    }

    /** The spans of real characters, merged into runs per page, in spoken order. */
    fun anchors(): List<Anchor> {
        val runs = mutableListOf<Anchor>()
        var current: Anchor? = null
        for (i in 0 until length) {
            if (ends[i] <= starts[i]) continue
            val run = current
            current = if (run != null && run.absorbs(pages[i], starts[i])) {
                run.copy(charEnd = maxOf(run.charEnd, ends[i]))
            } else {
                run?.let(runs::add)
                Anchor(pages[i], starts[i], ends[i])
            }
        }
        current?.let(runs::add)
        return runs
    }

    /** Same page, and starting inside the run or just after it (a line break, trimmed spaces). */
    private fun Anchor.absorbs(page: Int, start: Int): Boolean =
        page == this.page && start in charStart..charEnd + TextTuning.ANCHOR_MAX_GAP

    internal fun copyInto(out: SourcedBuilder, from: Int, to: Int) {
        for (i in from until to) out.appendChar(text[i], pages[i], starts[i], ends[i])
    }

    override fun toString(): String = text

    companion object {
        /** [text] taken as is from [page], starting at [offset] in its extracted text. */
        fun of(text: String, page: Int, offset: Int): SourcedText = SourcedText(
            text,
            IntArray(text.length) { page },
            IntArray(text.length) { offset + it },
            IntArray(text.length) { offset + it + 1 },
        )
    }
}

/** Builds a [SourcedText] character by character. */
internal class SourcedBuilder {
    private val chars = StringBuilder()
    private var pages = IntArray(INITIAL)
    private var starts = IntArray(INITIAL)
    private var ends = IntArray(INITIAL)

    val text: CharSequence get() = chars

    val length: Int get() = chars.length

    fun appendChar(c: Char, page: Int, start: Int, end: Int) {
        if (chars.length == pages.size) grow()
        pages[chars.length] = page
        starts[chars.length] = start
        ends[chars.length] = end
        chars.append(c)
    }

    fun append(source: SourcedText, from: Int = 0, to: Int = source.length) = source.copyInto(this, from, to)

    /** Appends [replacement] for the source range; an empty one widens the last character instead. */
    fun appendSpan(replacement: String, page: Int, start: Int, end: Int) {
        if (replacement.isEmpty()) {
            val last = chars.length - 1
            if (last >= 0 && pages[last] == page && ends[last] in start..end) ends[last] = end
            return
        }
        replacement.forEach { appendChar(it, page, start, end) }
    }

    /** Appends characters our code adds (a joining space), with no source of their own. */
    fun appendInserted(s: String) {
        val last = chars.length - 1
        val page = if (last >= 0) pages[last] else 0
        val at = if (last >= 0) ends[last] else 0
        s.forEach { appendChar(it, page, at, at) }
    }

    val lastChar: Char? get() = if (chars.isEmpty()) null else chars[chars.length - 1]

    /** Removes the last character; the one before takes over its span, so the anchor stays whole. */
    fun deleteLast() {
        val last = chars.length - 1
        if (last < 0) return
        chars.setLength(last)
        if (last > 0 && pages[last - 1] == pages[last] && ends[last - 1] <= ends[last]) ends[last - 1] = ends[last]
    }

    fun clear() {
        chars.setLength(0)
    }

    /** Drops trailing whitespace. */
    fun trimEnd() {
        while (chars.isNotEmpty() && chars[chars.length - 1].isWhitespace()) chars.setLength(chars.length - 1)
    }

    fun build(): SourcedText = SourcedText(
        chars.toString(),
        pages.copyOf(chars.length),
        starts.copyOf(chars.length),
        ends.copyOf(chars.length),
    )

    private fun grow() {
        val size = pages.size * 2
        pages = pages.copyOf(size)
        starts = starts.copyOf(size)
        ends = ends.copyOf(size)
    }

    private companion object {
        const val INITIAL = 64
    }
}
