// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Joins cleaned lines into paragraphs (step 4 and the paragraph pauses of §4.2). A paragraph
 * decision looks only at the two lines either side of it, so the same pages always give the same
 * paragraphs whatever was extracted first. A failed or scanned page (null) ends the paragraph.
 * A page's footnotes are read once the paragraph running at its end is finished, never mid-sentence.
 */
internal class ParagraphBuilder(words: WordList) {
    private val joiner = LineJoiner(words)

    fun build(pages: List<CleanPage?>): List<SourcedText> {
        val out = mutableListOf<SourcedText>()
        val notes = mutableListOf<SourcedText>()
        val current = SourcedBuilder()
        var prev: CleanLine? = null
        var prevPage: CleanPage? = null
        val flush = {
            if (current.length > 0) out += clean(current.build())
            current.clear()
            out += notes
            notes.clear()
        }
        for (page in pages) {
            if (page == null) {
                flush()
                prev = null
                prevPage = null
                continue
            }
            if (page.body.isEmpty()) {
                // A page with nothing to read ends the paragraph before it (owner 13 Dec 2026, audit TX-20).
                flush()
                prev = null
                prevPage = null
            }
            for (line in page.body) {
                val before = prev
                if (before != null && breaksBefore(before, line, page, prevPage === page)) flush()
                joiner.append(current, line.text.trim())
                prev = line
                prevPage = page
            }
            notes += footnoteParagraphs(page)
        }
        flush()
        return out.filter { it.length > 0 }
    }

    private fun footnoteParagraphs(page: CleanPage): List<SourcedText> {
        val out = mutableListOf<SourcedText>()
        val current = SourcedBuilder()
        page.footnotes.forEach { line ->
            val text = line.text.trim()
            if (current.length > 0 && text.text.firstOrNull()?.isDigit() == true) {
                out += clean(current.build())
                current.clear()
            }
            joiner.append(current, text)
        }
        if (current.length > 0) out += clean(current.build())
        return out
    }

    private fun breaksBefore(prev: CleanLine, line: CleanLine, page: CleanPage, samePage: Boolean): Boolean {
        if (prev.wide != line.wide) return true // into or out of a title that spans the columns
        val pitch = line.column.pitch
        val wideGap = samePage && line.column === prev.column && pitch > 0f &&
            line.bounds.top - prev.bounds.top > TextTuning.PARAGRAPH_PITCH * pitch
        val indent = TextTuning.INDENT * page.width
        val indented = line.bounds.left - line.column.left > indent && prev.bounds.left - prev.column.left <= indent / 2
        return wideGap || indented || endsShort(prev, line)
    }

    /** A short line that ends a sentence, or is followed by a capital: the end of a paragraph or a heading. */
    private fun endsShort(prev: CleanLine, line: CleanLine): Boolean {
        val column = prev.column
        val short = prev.bounds.right < column.right - TextTuning.SHORT_LINE * (column.right - column.left)
        val last = prev.text.trim().text.lastOrNull()
        val first = line.text.trim().text.firstOrNull()
        return short && last != null && first != null && (last in TERMINAL || startsSentence(first))
    }

    private fun startsSentence(first: Char) = first.isUpperCase() || first.isDigit() || first == '"'

    companion object {
        private const val TERMINAL = ".!?:\"')"

        /** Removes soft hyphens left inside lines and collapses runs of spaces. */
        fun clean(text: SourcedText): SourcedText =
            text.replace(SOFT_HYPHEN) { "" }.replace(SPACES) { " " }.trim()

        private val SOFT_HYPHEN = portableRegex("­")
        private val SPACES = portableRegex("""\s{2,}""")
    }
}

/** Joins one line onto the text before it: with a space, or across a hyphen (F06 step 4). */
internal class LineJoiner(private val words: WordList) {
    fun append(out: SourcedBuilder, line: SourcedText) {
        if (line.length == 0) return
        if (out.length > 0) join(out, line.text)
        out.append(line)
    }

    private fun join(out: SourcedBuilder, next: String) {
        when (out.lastChar) {
            SOFT -> out.deleteLast()
            '-' -> if (!dehyphenate(out, next)) out.appendInserted(" ")
            else -> out.appendInserted(" ")
        }
    }

    /**
     * "infor-" + "mation" joins because "information" is a word; "self-" + "aware" keeps the
     * hyphen because "selfaware" is not. Returns false if this is not a broken word at all.
     */
    private fun dehyphenate(out: SourcedBuilder, next: String): Boolean {
        val text = out.text
        val before = text.getOrNull(text.length - 2)
        if (before == null || !before.isLetter() || next.firstOrNull()?.isLetter() != true) return false
        var start = text.length - 1
        while (start > 0 && text[start - 1].isLetter()) start--
        val prefix = text.subSequence(start, text.length - 1)
        val suffix = next.takeWhile { it.isLetter() }
        // "INTER-" + "NATIONAL" joins as an all-caps word does (owner 13 Dec 2026, audit TX-20).
        val caps = prefix.all(Char::isUpperCase) && suffix.isNotEmpty() && suffix.all(Char::isUpperCase)
        if ((next[0].isLowerCase() || caps) && words.isWordOrInflection("$prefix$suffix")) out.deleteLast()
        return true
    }

    private companion object {
        const val SOFT = '­'
    }
}
