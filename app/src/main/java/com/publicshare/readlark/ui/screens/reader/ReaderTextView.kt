// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.EmptyState
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed

/** One speech unit as the text view shows it (F06 output): its [id] and its exact words. */
@Immutable
data class ReaderSentence(val id: Int, val text: String)

/** A block of the text view: a heading, a paragraph of sentences, or a skipped scanned page. */
@Immutable
sealed interface ReaderBlock {
    val key: String

    data class Heading(val sentence: ReaderSentence) : ReaderBlock {
        override val key get() = "h${sentence.id}"
    }

    data class Paragraph(val sentences: List<ReaderSentence>) : ReaderBlock {
        override val key get() = "p${sentences.first().id}"
    }

    /** F07: a scanned page inside a readable book is skipped with a one-line divider. */
    data class ScanDivider(val page: Int) : ReaderBlock {
        override val key get() = "s$page"
    }
}

/**
 * RD2: the text view's [blocks] (exactly the spoken units, F07), the [current] sentence, the app's
 * [textSize] in sp, and [scanOnly] for a book with no text at all (E-IMP-04). [pressed] is the
 * sentence under a finger; the view sets it itself, and the debug menu sets it to show the state.
 */
@Immutable
data class ReaderTextState(
    val blocks: List<ReaderBlock>,
    val current: Int? = null,
    val textSize: Int = TEXT_SIZE_DEFAULT,
    val scanOnly: Boolean = false,
    val pressed: Int? = null,
)

/**
 * RD2 Reader, text view (F07): the cleaned text in the app theme, in `body-lg` at the app's text
 * size (times the system font scale), 20 dp from the sides. The current sentence has the
 * `highlight` fill, plus the 2 dp `highlight-edge` underline while it plays ([underline]). A tap
 * on a sentence calls [onSentence] with it; a long press on a paragraph offers Read from here and
 * Copy, which TalkBack reaches as the paragraph's custom actions. Nothing here plays by itself
 * (I5): the caller decides what a tap does.
 */
@Composable
fun ReaderTextView(
    state: ReaderTextState,
    underline: Boolean,
    onSentence: (Int) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    if (state.scanOnly) {
        Box(modifier.fillMaxSize().padding(horizontal = Spacing.space6), contentAlignment = Alignment.Center) {
            EmptyState(AppIcon.Description, stringResource(R.string.scan_only_book))
        }
        return
    }
    val body = readerBodyStyle(state.textSize)
    val inset = ComponentDimens.readerTextInset
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = inset, end = inset, top = Spacing.space1, bottom = Spacing.space4),
    ) {
        items(state.blocks, key = { it.key }) { block ->
            val look = SentenceLook(state.current, state.pressed, underline)
            when (block) {
                is ReaderBlock.Heading -> SentenceText(
                    listOf(block.sentence),
                    MaterialTheme.typography.titleMedium.untrimmed(),
                    look,
                    onSentence,
                    onCopy,
                    Modifier.padding(bottom = Spacing.space3),
                    isHeading = true,
                )
                is ReaderBlock.Paragraph -> SentenceText(
                    block.sentences,
                    body,
                    look,
                    onSentence,
                    onCopy,
                    Modifier.padding(bottom = Spacing.space4),
                )
                is ReaderBlock.ScanDivider -> ScanDivider(block.page, Modifier.padding(bottom = Spacing.space4))
            }
        }
    }
}

/** RD2 `t-body-lg` at [size] sp: 18/28 by default, 24/36 at 24 (ar.css `.x24`). */
@Composable
internal fun readerBodyStyle(size: Int): TextStyle = MaterialTheme.typography.bodyLarge
    .copy(fontSize = size.sp, lineHeight = (size + maxOf(MIN_LEADING, size / 2)).sp)
    .untrimmed()

@Immutable
private data class SentenceLook(val current: Int?, val pressed: Int?, val underline: Boolean)

/** Where a sentence sits in its paragraph's text. */
private data class SentenceRange(val id: Int, val range: IntRange)

@Composable
private fun SentenceText(
    sentences: List<ReaderSentence>,
    style: TextStyle,
    look: SentenceLook,
    onSentence: (Int) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier,
    isHeading: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val x = AppTheme.extended
    val (text, ranges) = remember(sentences) { joinSentences(sentences) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var pressed by remember(look.pressed) { mutableStateOf(look.pressed) }
    var menu by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onSentence)
    val first = sentences.first().id
    val readFrom = stringResource(R.string.action_read_from_here)
    val copy = stringResource(R.string.action_copy)
    val em = with(LocalDensity.current) { style.fontSize.toPx() }
    val pressedColor = colors.onBackground.copy(alpha = ComponentDimens.PRESSED_ALPHA)
    Box(modifier.fillMaxWidth()) {
        Text(
            text,
            style = style,
            color = colors.onBackground,
            onTextLayout = { layout = it },
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val l = layout ?: return@drawBehind
                    fun boxes(id: Int) = ranges.firstOrNull { it.id == id }?.let { l.lineBoxes(it.range, em) }.orEmpty()
                    look.current?.let { drawHighlight(boxes(it), x.highlight, x.highlightEdge, look.underline) }
                    if (menu) ranges.forEach { drawHighlight(l.lineBoxes(it.range, em), pressedColor, null, false) }
                    pressed?.let { drawHighlight(boxes(it), pressedColor, null, false) }
                }
                .pointerInput(ranges) {
                    detectTapGestures(
                        onPress = { at ->
                            pressed = layout?.sentenceAt(at, ranges)
                            tryAwaitRelease()
                            pressed = null
                        },
                        onTap = { at -> layout?.sentenceAt(at, ranges)?.let(tap) },
                        onLongPress = { menu = true },
                    )
                }
                .semantics {
                    if (isHeading) heading()
                    customActions = listOf(
                        CustomAccessibilityAction(readFrom) { onSentence(first); true },
                        CustomAccessibilityAction(copy) { onCopy(text); true },
                    )
                },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(readFrom) }, onClick = { menu = false; onSentence(first) })
            DropdownMenuItem(text = { Text(copy) }, onClick = { menu = false; onCopy(text) })
        }
    }
}

/** F07: "Page {n} is a scan" between two `rule` hairlines, muted `caption`. */
@Composable
private fun ScanDivider(page: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), ComponentDimens.hairline, colors.outlineVariant)
        Text(
            stringResource(R.string.scan_divider, page),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.weight(1f), ComponentDimens.hairline, colors.outlineVariant)
    }
}

private fun joinSentences(sentences: List<ReaderSentence>): Pair<String, List<SentenceRange>> {
    val text = StringBuilder()
    val ranges = sentences.map { s ->
        if (text.isNotEmpty()) text.append(' ')
        val words = s.text.trim()
        val start = text.length
        text.append(words)
        SentenceRange(s.id, start until text.length)
    }
    return text.toString() to ranges
}

/** The sentence under [at], or the next one when [at] is on the space between two; null off the text. */
private fun TextLayoutResult.sentenceAt(at: Offset, ranges: List<SentenceRange>): Int? {
    val line = getLineForVerticalPosition(at.y)
    val inside = at.y <= getLineBottom(line) && at.x >= getLineLeft(line) && at.x <= getLineRight(line)
    val offset = getOffsetForPosition(at)
    return if (inside) ranges.firstOrNull { offset <= it.range.last }?.id else null
}

/**
 * The sentence's box on each line it touches: from its first to its last glyph, and from the
 * font's ascent to its descent around the baseline (CSS paints an inline background over the
 * font's content area, not the whole line, so lines keep a gap between them).
 */
private fun TextLayoutResult.lineBoxes(range: IntRange, em: Float): List<Rect> =
    (getLineForOffset(range.first)..getLineForOffset(range.last)).mapNotNull { line ->
        val start = maxOf(range.first, getLineStart(line))
        val end = minOf(range.last, getLineEnd(line, visibleEnd = true) - 1)
        if (end < start) return@mapNotNull null
        val base = getLineBaseline(line)
        val left = getBoundingBox(start).left
        val right = getBoundingBox(end).right
        Rect(left, base - em * FONT_ASCENT_EM, right, base + em * FONT_DESCENT_EM)
    }

/** `highlight` fill in a 4 dp rounded box, 2 dp wider each side, with the [edge] along its foot. */
private fun DrawScope.drawHighlight(boxes: List<Rect>, fill: Color, edge: Color?, underline: Boolean) {
    val pad = ComponentDimens.textHighlightPad.toPx()
    val radius = CornerRadius(ComponentDimens.textHighlightRadius.toPx())
    val foot = ComponentDimens.highlightEdge.toPx()
    boxes.forEach { b ->
        val box = Rect(b.left - pad, b.top, b.right + pad, b.bottom)
        clipPath(Path().apply { addRoundRect(RoundRect(box, radius)) }) {
            drawRect(fill, box.topLeft, box.size)
            if (underline && edge != null) drawRect(edge, Offset(box.left, box.bottom - foot), Size(box.width, foot))
        }
    }
}

private const val MIN_LEADING = 10 // sp between lines at small sizes: 14/24, 18/28
private const val FONT_ASCENT_EM = 1.066f // Manrope hhea ascender 2132 / 2000
private const val FONT_DESCENT_EM = 0.3f // Manrope hhea descender 600 / 2000
