// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

/** F06 "Read footnotes": on reads them after the page's text; off drops them (A3 `footnotes`). */
enum class FootnoteMode { END_OF_PAGE, SKIP }

data class PipelineOptions(val footnotes: FootnoteMode = FootnoteMode.END_OF_PAGE)

/** §4.2: our code inserts these pauses after a unit. */
enum class PauseAfter { SENTENCE, PARAGRAPH }

/**
 * One thing the voice says (§4.2, A3 SpeechUnit). [text] is what is spoken; [anchors] point at the
 * PDF's own text, so highlight and resume always land on the page. [index] and [paragraphId] count
 * from 0 within the pages processed together.
 */
data class SpeechUnit(
    val index: Int,
    val text: String,
    val anchors: List<Anchor>,
    val paragraphId: Int,
    val pauseAfter: PauseAfter,
    val estPhonemes: Int,
)

/** Why a page failed on its own (I11): the rest of the book is unaffected. Logged without text. */
enum class PageFailure { MALFORMED, OVER_BUDGET, ERROR }

data class PageResult(val index: Int, val status: PageStatus, val failure: PageFailure? = null)

data class DocumentText(val pages: List<PageResult>, val units: List<SpeechUnit>)

/**
 * The text pipeline (§4.1): NFKC, layout cleanup, dehyphenation, paragraphs, sentences, speech
 * normalization, unit splitting, anchors. Pure Kotlin and locale-free (I10): the same pages give
 * byte-identical units under any default locale. A bad page fails alone (I11, U07); a page over
 * the budget fails and is skipped (U08).
 */
class TextPipeline(
    private val words: WordList = WordList.bundled,
    private val options: PipelineOptions = PipelineOptions(),
    private val budget: PageBudget = PageBudget(),
) {
    /**
     * A run of consecutive pages, in order. [pageCount] is the whole book's: header windows (§4.1)
     * use real page numbers, so a run gives the same text as the whole book wherever its pages'
     * windows are inside the run ([ExtractionOrder.segmentationPages]).
     */
    fun process(pages: List<PageText>, pageCount: Int = pages.size): DocumentText {
        val results = arrayOfNulls<PageResult>(pages.size)
        val prepared = pages.mapIndexed { position, page ->
            isolated(page, results, position) { watch -> prepare(page, watch) }
        }
        val byIndex = prepared.filterNotNull().associateBy { it.index }
        val cleaner = LayoutCleaner(options.footnotes)
        val clean = prepared.mapIndexed { position, page ->
            page?.let {
                val window = LayoutCleaner.windowFor(it.index, pageCount).mapNotNull { i -> byIndex[i] }
                isolated(pages[position], results, position) { watch ->
                    cleaner.clean(it, window).also { watch.check() }
                }
            }
        }
        pages.forEachIndexed { i, page -> if (results[i] == null) results[i] = PageResult(page.index, page.status) }
        return DocumentText(results.map { checkNotNull(it) }, units(ParagraphBuilder(words).build(clean)))
    }

    /**
     * Pasted text (§4.1): skips extraction and layout cleanup. Anchors use page 0 and offsets in
     * [text]. A blank line starts a new paragraph; single line breaks join (with dehyphenation).
     */
    fun processPaste(text: String): DocumentText {
        val joiner = LineJoiner(words)
        val paragraphs = mutableListOf<SourcedText>()
        val current = SourcedBuilder()
        var offset = 0
        text.split('\n').forEach { raw ->
            val line = CharNormalizer.line(raw, 0, offset).trim()
            offset += raw.length + 1
            if (line.length == 0) {
                if (current.length > 0) paragraphs += ParagraphBuilder.clean(current.build())
                current.clear()
            } else {
                joiner.append(current, line)
            }
        }
        if (current.length > 0) paragraphs += ParagraphBuilder.clean(current.build())
        return DocumentText(listOf(PageResult(0, PageStatus.OK)), units(paragraphs))
    }

    private fun prepare(page: PageText, watch: PageBudget.Watch): PreparedPage? {
        if (page.status != PageStatus.OK) return null
        if (!page.hasValidGeometry()) throw MalformedPage()
        if (page.lines.sumOf { it.text.length + 1 } > budget.maxChars) throw PageBudget.OverBudget()
        var offset = 0
        val lines = page.lines.map { line ->
            Line(CharNormalizer.line(line.text, page.index, offset), line.bounds.ordered(), line.fontSizePt).also {
                offset += line.text.length + 1
                watch.check()
            }
        }
        return PreparedPage(page.index, page.widthPt, page.heightPt, lines)
    }

    private fun PageText.hasValidGeometry(): Boolean =
        widthPt.isFinite() && heightPt.isFinite() && widthPt > 0f && heightPt > 0f && lines.all { it.bounds.isFinite() }

    private fun PdfRect.isFinite(): Boolean = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite()

    /** Audit TX-12: a box a broken PDF gives inside out is put right, so column gaps never go negative. */
    private fun PdfRect.ordered(): PdfRect = if (left <= right && top <= bottom) {
        this
    } else {
        PdfRect(minOf(left, right), minOf(top, bottom), maxOf(left, right), maxOf(top, bottom))
    }

    /** Runs [block] for one page; anything it throws fails that page only (I11). */
    // I11: no page may stop the book, whatever it throws; the failure is kept in the page's result.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun <T : Any> isolated(
        page: PageText,
        results: Array<PageResult?>,
        position: Int,
        block: (PageBudget.Watch) -> T?,
    ): T? = try {
        block(budget.start())
    } catch (e: MalformedPage) {
        results[position] = PageResult(page.index, PageStatus.FAILED, PageFailure.MALFORMED)
        null
    } catch (e: PageBudget.OverBudget) {
        results[position] = PageResult(page.index, PageStatus.FAILED, PageFailure.OVER_BUDGET)
        null
    } catch (e: RuntimeException) {
        results[position] = PageResult(page.index, PageStatus.FAILED, PageFailure.ERROR)
        null
    }

    private fun units(paragraphs: List<SourcedText>): List<SpeechUnit> {
        val out = mutableListOf<SpeechUnit>()
        paragraphs.forEachIndexed { paragraphId, paragraph ->
            val sentences = SentenceSplitter.split(paragraph.text).map { paragraph.substring(it.first, it.last + 1) }
            val pieces = UnitSplitter.mergeShort(
                sentences.map(SpeechNormalizer::normalize).filter { it.length > 0 }.flatMap(UnitSplitter::split),
            )
            pieces.forEachIndexed { i, unit ->
                val pause = if (i == pieces.size - 1) PauseAfter.PARAGRAPH else PauseAfter.SENTENCE
                val est = Phonemes.estimate(unit.text)
                out += SpeechUnit(out.size, unit.text, unit.anchors(), paragraphId, pause, est)
            }
        }
        return out
    }

    private class MalformedPage : RuntimeException()
}

/** §4.3: about 2 s and 200k characters per page [A] (U08). [ticker] gives nanoseconds; tests fake it. */
class PageBudget(
    val maxChars: Int = TextTuning.MAX_PAGE_CHARS,
    private val maxNanos: Long = TextTuning.MAX_PAGE_MILLIS * NANOS_PER_MILLI,
    private val ticker: () -> Long = System::nanoTime,
) {
    fun start(): Watch = Watch(ticker())

    inner class Watch internal constructor(private val started: Long) {
        fun check() {
            if (ticker() - started > maxNanos) throw OverBudget()
        }
    }

    class OverBudget : RuntimeException()

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
