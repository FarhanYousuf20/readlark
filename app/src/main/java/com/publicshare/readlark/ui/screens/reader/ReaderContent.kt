// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import com.publicshare.readlark.playback.BookUnits
import com.publicshare.readlark.text.Anchor
import com.publicshare.readlark.text.DocumentText
import com.publicshare.readlark.text.PageStatus

/** Where a sentence starts in the PDF: the page and the character in its extracted text (§4.2). */
data class SentencePlace(val page: Int, val charStart: Int)

/**
 * The text view's content (F07 RD2): exactly the spoken units, in order, in paragraphs, with a
 * divider for each scanned page inside the book. Built part by part (§4.3); a sentence's id is
 * `part × PART_IDS + its index in the part`, so ids never change as more parts load. [places] maps
 * each id to where it starts, for tap-to-read and the highlight.
 */
data class ReaderContent(
    val blocks: List<ReaderBlock>,
    val places: Map<Int, SentencePlace>,
    /** Every anchor of each sentence: the page view's highlight (a sentence can span lines and pages). */
    val anchors: Map<Int, List<Anchor>> = emptyMap(),
) {
    /** The sentence at [place], or the last one starting before it (§9 resume rule); null if none loaded. */
    fun idAt(place: SentencePlace): Int? {
        // Audit UI-10: a binary search over the places in reading order, built once, instead of a
        // filtered copy of every sentence twice a second.
        val target = place.page.toLong() * PAGE_SPAN + place.charStart
        var low = 0
        var high = order.size - 1
        var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (order[mid].first <= target) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return if (found >= 0) order[found].second else firstId
    }

    /** (place in reading order, id), sorted: [idAt]'s index. */
    private val order: List<Pair<Long, Int>> by lazy {
        places.map { (id, p) -> p.page.toLong() * PAGE_SPAN + p.charStart to id }
            .sortedWith(compareBy({ it.first }, { it.second }))
    }

    private val firstId: Int? by lazy { places.keys.minOrNull() }

    /** The block holding sentence [id], for scrolling to it. */
    fun blockOf(id: Int): Int = blocks.indexOfFirst { block ->
        when (block) {
            is ReaderBlock.Paragraph -> block.sentences.any { it.id == id }
            is ReaderBlock.Heading -> block.sentence.id == id
            is ReaderBlock.ScanDivider -> false
        }
    }

    companion object {
        /** Sentence ids per part: far more than a 10-page part holds. */
        const val PART_IDS = 100_000
        private const val PAGE_SPAN = 1_000_000L

        val EMPTY = ReaderContent(emptyList(), emptyMap())

        /** One part's blocks: paragraphs of its units, and a divider at each scanned page (F07). */
        fun of(part: Int, text: DocumentText): ReaderContent {
            val blocks = mutableListOf<ReaderBlock>()
            val places = HashMap<Int, SentencePlace>()
            val anchors = HashMap<Int, List<Anchor>>()
            val scanned = text.pages.filter { it.status == PageStatus.SCANNED }.map { it.index }.toSortedSet()
            val first = part * BookUnits.PART_PAGES
            val partPages = first until first + BookUnits.PART_PAGES
            var paragraph = mutableListOf<ReaderSentence>()
            var paragraphId: Int? = null
            fun close() {
                if (paragraph.isNotEmpty()) blocks += ReaderBlock.Paragraph(paragraph)
                paragraph = mutableListOf()
            }
            text.units.forEachIndexed { i, unit ->
                val anchor = unit.anchors.firstOrNull()
                val page = anchor?.page ?: first
                // A scanned page before this unit's page gets its divider here, in reading order.
                while (scanned.isNotEmpty() && scanned.first() < page) {
                    val skipped = scanned.first().also { scanned.remove(it) }
                    if (skipped in partPages) {
                        close()
                        blocks += ReaderBlock.ScanDivider(skipped + 1)
                    }
                }
                if (unit.paragraphId != paragraphId) close()
                paragraphId = unit.paragraphId
                val id = part * PART_IDS + i
                paragraph += ReaderSentence(id, unit.text)
                places[id] = SentencePlace(page, anchor?.charStart ?: 0)
                anchors[id] = unit.anchors
            }
            close()
            scanned.filter { it in partPages }.forEach { blocks += ReaderBlock.ScanDivider(it + 1) }
            return ReaderContent(blocks, places, anchors)
        }

        /**
         * Parts in book order, as one content: one pass, each map built once (crash and ANR audit,
         * 9 Dec 2026: folding `acc + map` copied the growing map for every part).
         */
        fun join(parts: Map<Int, ReaderContent>): ReaderContent {
            val ordered = parts.toSortedMap().values
            val places = HashMap<Int, SentencePlace>()
            val anchors = HashMap<Int, List<Anchor>>()
            ordered.forEach { c ->
                places.putAll(c.places)
                anchors.putAll(c.anchors)
            }
            return ReaderContent(ordered.flatMap { it.blocks }, places, anchors)
        }
    }
}
