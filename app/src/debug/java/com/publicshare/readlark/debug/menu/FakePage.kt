// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.ui.components.pageHighlight
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/*
 * The Reader's page is a rendered PDF page in the app. With no renderer in the debug menu or the
 * JVM tests, these demos draw a stand-in page in the RD1 mockup's words: the document's own black
 * ink on white paper (a PDF's colours, not the app's), at fixed sizes that ignore the font scale as
 * a page image does. The highlight is the app's real overlay, fed the sentence's line boxes.
 */

/** One stand-in page: its paragraphs, the spoken sentence and where it is, and what closes the page. */
internal data class FakePage(
    val paragraphs: List<String>,
    val spoken: String,
    val spokenParagraph: Int,
    val footer: String?,
    val ending: String? = null,
    val header: String = "THE QUIET ENGINE",
)

private val PARAGRAPHS = listOf(
    "By the time the river froze, the town had stopped asking where the sound came from. It was simply " +
        "there, under the wind and the dogs and the church bell, a floor that every other noise stood on.",
    "Ada climbed the ridge on the third morning of the cold. The engine did not roar; it hummed, and the " +
        "hum carried the whole valley. She had expected smoke, or a wheel, or a door in the hill. There was " +
        "only the sound, and the frost on the grass lying flat in one direction, as if combed.",
    "She knelt and put her palm to the ground. Warm. Not warm like a hearth, warm like a sleeping animal, " +
        "a slow warmth that came and went.",
    "Behind her, the town began its day without her: shutters, a cart, someone calling a name she did " +
        "not catch.",
)

/** RD1: page 128, the engine sentence spoken. */
internal val PAGE_128 = FakePage(
    PARAGRAPHS,
    "The engine did not roar; it hummed, and the hum carried the whole valley.",
    spokenParagraph = 1,
    footer = "128",
)

private val PAGE_1_PARAGRAPHS = listOf(
    "Nobody in the town could say when the sound had started. Some said the spring after the flood; old " +
        "Marek said it had always been there, and they had only now stopped talking long enough to hear it.",
    "It was low and even, lower than any voice, and it came from everywhere at once. Children put their ears " +
        "to the well stones and swore it was louder there. Dogs ignored it. The church bell, which had always " +
        "rung a little flat, now seemed to ring in tune with something under the hill.",
    "Ada was nine that winter. She kept a notebook of the places where the sound was strongest, and by " +
        "spring the notebook had a map in it.",
)

/** F11 steps 4 to 9: page 1 of the first book, with [spoken] lit in paragraph [paragraph]. */
internal fun page1(spoken: String, paragraph: Int) =
    FakePage(PAGE_1_PARAGRAPHS, spoken, paragraph, footer = "1", header = "CHAPTER 1 · THE HUM")

/** PL2: the last page, its last sentence spoken, then THE END. */
internal val PAGE_312 = FakePage(
    listOf(
        "In the spring the river ran again, and nobody noticed for a week that the hum had stopped.",
        "Ada kept the notebook, and the map, and the warm stone from the ridge.",
    ),
    "Ada kept the notebook, and the map, and the warm stone from the ridge.",
    spokenParagraph = 1,
    footer = null,
    ending = "THE END",
)
private const val INK_ALPHA = 0.9f
private const val MUTED_INK_ALPHA = 0.6f
private const val PAGE_TEXT = 11.5f // RD1 .page font-size 11.5px, line-height 17px
private const val PAGE_LINE = 17f
private const val PAGE_SMALL = 10f
private const val PAGE_TRACKING = 0.6f
private const val END_TRACKING = 4f // PL2: "THE END" letter-spacing 4px, 40px above
private const val END_GAP = 40
private const val SCAN_LINES = 26
private const val SCAN_PAPER_ALPHA = 0.06f
private const val SCAN_LINE_ALPHA = 0.1f
private const val SCAN_LINE_WIDTH = 1.5f

internal fun Dp.fixedSp(density: androidx.compose.ui.unit.Density) = with(density) { toSp() }

/** A stand-in for [page], with its spoken sentence lit by the real [pageHighlight] overlay. */
@Composable
internal fun FakeTextPage(highlight: Boolean = true, page: FakePage = PAGE_128) {
    val density = LocalDensity.current
    val ink = Color.Black.copy(alpha = INK_ALPHA)
    val muted = Color.Black.copy(alpha = MUTED_INK_ALPHA)
    // The mockup's page is set in the app's font; a real PDF brings its own.
    val font = MaterialTheme.typography.bodyMedium.fontFamily
    val body = TextStyle(
        color = ink,
        fontFamily = font,
        fontSize = PAGE_TEXT.dp.fixedSp(density),
        lineHeight = PAGE_LINE.dp.fixedSp(density),
    )
    val small = TextStyle(color = muted, fontFamily = font, fontSize = PAGE_SMALL.dp.fixedSp(density))
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(2) }
    // Read while drawing: the boxes follow any later layout (the system bars arriving) at once.
    val rects = {
        val (p, q) = coords.map { c -> c?.takeIf { it.isAttached } }
        when {
            !highlight || p == null || q == null -> emptyList()
            else -> sentenceBoxes(layout, page.spoken, p.localPositionOf(q, Offset.Zero), p.size)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .onPlaced { coords[0] = it }
            .pageHighlight(AppTheme.extended.pageHighlight, rects)
            .clearAndSetSemantics {}
            .padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space6, bottom = Spacing.space4),
    ) {
        Text(page.header, style = small.copy(letterSpacing = PAGE_TRACKING.dp.fixedSp(density)))
        page.paragraphs.forEachIndexed { i, text ->
            val spoken = i == page.spokenParagraph
            Text(
                text,
                style = body,
                modifier = Modifier
                    .padding(top = Spacing.space2)
                    .then(if (spoken) Modifier.onPlaced { coords[1] = it } else Modifier),
                onTextLayout = { if (spoken) layout = it },
            )
        }
        PageClose(page, body.copy(color = muted, letterSpacing = END_TRACKING.dp.fixedSp(density)), small)
    }
}

/** What closes the page: "THE END" on the last page, else the page number. */
@Composable
private fun PageClose(page: FakePage, ending: TextStyle, small: TextStyle) {
    val centred = Modifier.fillMaxWidth()
    page.ending?.let { Text(it, centred.padding(top = END_GAP.dp), style = ending, textAlign = TextAlign.Center) }
    page.footer?.let { Text(it, centred.padding(top = Spacing.space3), style = small, textAlign = TextAlign.Center) }
}

/** The spoken sentence's line boxes as fractions of the page, as the anchors would give them. */
private fun sentenceBoxes(layout: TextLayoutResult?, spoken: String, origin: Offset, page: IntSize): List<Rect> {
    val start = layout?.layoutInput?.text?.text?.indexOf(spoken) ?: -1
    val empty = page.width == 0 || page.height == 0
    if (layout == null || start < 0 || empty) return emptyList()
    val end = start + spoken.length
    return (layout.getLineForOffset(start)..layout.getLineForOffset(end - 1)).map { line ->
        val first = layout.getBoundingBox(maxOf(start, layout.getLineStart(line)))
        val last = layout.getBoundingBox(minOf(end, layout.getLineEnd(line, visibleEnd = true)) - 1)
        val box = Rect(first.left, first.top, last.right, last.bottom).translate(origin)
        val (w, h) = page.width.toFloat() to page.height.toFloat()
        Rect(box.left / w, box.top / h, box.right / w, box.bottom / h)
    }
}

/** A stand-in scanned page: ruled grey lines on beige, as RD1-scan draws it. No text layer. */
@Composable
internal fun FakeScanPage() {
    val paper = Color.Black.copy(alpha = SCAN_PAPER_ALPHA)
    val line = Color.Black.copy(alpha = SCAN_LINE_ALPHA)
    Column(Modifier.fillMaxSize().background(Color.White).clearAndSetSemantics {}.padding(Spacing.space6)) {
        Canvas(Modifier.fillMaxSize().background(paper)) {
            val step = size.height / SCAN_LINES
            for (i in 1 until SCAN_LINES) {
                val y = i * step
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = SCAN_LINE_WIDTH * density)
            }
        }
    }
}

