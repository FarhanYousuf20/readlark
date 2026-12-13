// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/**
 * Builds pages with realistic geometry for the golden tests: justified paragraphs, first-line
 * indents, running heads, page numbers, columns and font sizes. Characters are half the font size
 * wide; lines step 1.3 times the font size.
 */
class PageDsl(private val index: Int, private val width: Float = LETTER_W, private val height: Float = LETTER_H) {
    private val lines = mutableListOf<TextLine>()
    var y = TOP_MARGIN

    fun line(
        text: String,
        left: Float,
        top: Float,
        right: Float = left + text.length * CHAR * SIZE,
        size: Float = SIZE,
    ) {
        lines += TextLine(text, PdfRect(left, top, right, top + size), size)
    }

    fun header(text: String) = centred(text, HEAD_Y, SMALL)

    fun footer(text: String) = centred(text, height - FOOT_FROM_BOTTOM, SMALL)

    fun centred(text: String, top: Float, size: Float = SIZE) {
        val w = text.length * CHAR * size
        line(text, (width - w) / 2, top, (width + w) / 2, size)
    }

    /** A heading on its own, centred, with space after it. */
    fun heading(text: String, size: Float = HEADING) {
        centred(text, y, size)
        y += size * 2.5f
    }

    /** Explicit lines, justified to [right] except the last; the first indented if [indent]. */
    fun block(
        vararg text: String,
        left: Float = MARGIN,
        right: Float = width - MARGIN,
        indent: Boolean = true,
        size: Float = SIZE,
    ) {
        text.forEachIndexed { i, t ->
            val l = if (i == 0 && indent) left + INDENT else left
            val r = if (i == text.size - 1) l + t.length * CHAR * size else right
            line(t, l, y, r, size)
            y += size * PITCH
        }
    }

    /** [text] wrapped to the measure, justified, as one paragraph. */
    fun paragraph(
        text: String,
        left: Float = MARGIN,
        right: Float = width - MARGIN,
        indent: Boolean = true,
        size: Float = SIZE,
    ) {
        val lines = wrap(text, ((right - left) / (CHAR * size)).toInt(), indent)
        block(*lines.toTypedArray(), left = left, right = right, indent = indent, size = size)
    }

    fun build(status: PageStatus = PageStatus.OK) = PageText(index, width, height, lines.toList(), status)

    companion object {
        const val LETTER_W = 612f
        const val LETTER_H = 792f
        const val MARGIN = 72f
        const val SIZE = 11f
        const val SMALL = 9f
        const val HEADING = 16f
        const val CHAR = 0.5f
        const val PITCH = 1.3f
        const val INDENT = 18f
        const val TOP_MARGIN = 80f
        const val HEAD_Y = 36f
        const val FOOT_FROM_BOTTOM = 40f

        fun wrap(text: String, measure: Int, indent: Boolean): List<String> {
            val out = mutableListOf<String>()
            var current = StringBuilder()
            text.split(' ').filter { it.isNotEmpty() }.forEach { word ->
                val limit = if (out.isEmpty() && indent) measure - 4 else measure
                if (current.isNotEmpty() && current.length + 1 + word.length > limit) {
                    out += current.toString()
                    current = StringBuilder()
                }
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
            if (current.isNotEmpty()) out += current.toString()
            return out
        }
    }
}

fun page(index: Int, width: Float = PageDsl.LETTER_W, height: Float = PageDsl.LETTER_H, block: PageDsl.() -> Unit) =
    PageDsl(index, width, height).apply(block).build()
