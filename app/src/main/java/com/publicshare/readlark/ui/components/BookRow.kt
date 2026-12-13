// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * The colour-block cover on `cover-1` to `cover-4` in turn ([index] is the row's place in the list):
 * the title's first letter, or an icon for pasted text.
 */
sealed interface BookCover {
    val index: Int

    data class Letter(val letter: Char, override val index: Int) : BookCover
    data class Symbol(val icon: AppIcon, override val index: Int) : BookCover
}

/** What the row shows under the meta line and on the right (DESIGN_SYSTEM.md › Book row › States). */
sealed interface BookRowStatus {
    /** Listening progress 0–100 (default and playing). */
    data class Listening(val percent: Int) : BookRowStatus

    data object Finished : BookRowStatus

    /** Never opened (pasted text, new): the percent only, no bar. */
    data object New : BookRowStatus

    /** Import running; [fraction] null while the length is unknown ("Copying file…"). */
    data class Importing(val fraction: Float?, val onCancel: () -> Unit) : BookRowStatus

    /** A line in `warning` (scan) or `danger` (failed), with an optional text action (Remove). */
    data class Problem(
        val message: String,
        val danger: Boolean,
        val actionLabel: String? = null,
        val onAction: () -> Unit = {},
    ) : BookRowStatus
}

/**
 * DESIGN_SYSTEM.md › Book row: one document in the Library. The whole row is one touch target that
 * opens the Reader; long-press opens Book actions. [current] (the book that is playing) sits on
 * `paper-raised`. Title is one line with ellipsis, two at large font scales, where the percent also
 * moves under the progress bar (F02: 200% font) and a problem's action under its line, so the
 * title and message keep the row's width.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookRow(
    title: String,
    meta: String,
    cover: BookCover,
    status: BookRowStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    current: Boolean = false,
    dimmed: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val faded = if (dimmed) Modifier.alpha(ComponentDimens.MISSING_ROW_ALPHA) else Modifier
    val source = remember { MutableInteractionSource() }
    val rule = colors.outlineVariant
    val large = LocalDensity.current.fontScale >= TWO_LINE_TITLE_SCALE
    PressedOverlay(colors.onBackground) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .focusRing(source, shape.radius())
                .then(if (current) Modifier.raisedGround(rule, colors.surfaceContainer, shape.radius()) else Modifier)
                .clip(shape)
                .combinedClickable(
                    interactionSource = source,
                    indication = ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .heightIn(min = ComponentDimens.rowMinHeight)
                .padding(Spacing.space3),
            horizontalArrangement = Arrangement.spacedBy(ComponentDimens.rowGap),
            // LB1-font200: once the text wraps, the cover stays level with the title.
            verticalAlignment = if (large) Alignment.Top else Alignment.CenterVertically,
        ) {
            Box(faded) { CoverTile(cover) }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                val twoLines = large
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    maxLines = if (twoLines) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = faded,
                )
                StatusLines(meta, status)
                if (large && status.showsPercent()) Percent(status, Modifier.padding(top = Spacing.space1))
                if (large && status is BookRowStatus.Problem && status.actionLabel != null) {
                    TextLinkButton(status.actionLabel, status.onAction)
                }
            }
            if (!large || !(status.showsPercent() || status is BookRowStatus.Problem)) Trailing(title, status)
        }
    }
}

@Composable
private fun StatusLines(meta: String, status: BookRowStatus) {
    val colors = MaterialTheme.colorScheme
    if (status is BookRowStatus.Problem) {
        val tint = if (status.danger) colors.error else AppTheme.extended.warning
        Row(
            horizontalArrangement = Arrangement.spacedBy(ComponentDimens.chipIconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(AppIcon.Error.res),
                null,
                tint = tint,
                modifier = Modifier.size(ComponentDimens.inlineIcon),
            )
            Text(status.message, style = MaterialTheme.typography.bodySmall, color = tint)
        }
        return
    }
    Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    val listened = stringResource(R.string.book_row_listened, (status as? BookRowStatus.Listening)?.percent ?: 0)
    when (status) {
        is BookRowStatus.Listening -> ProgressBar(status.percent / PERCENT, listened)
        BookRowStatus.Finished -> ProgressBar(1f, null)
        is BookRowStatus.Importing -> ProgressBar(status.fraction, meta)
        else -> Unit
    }
}

/** 4 dp bar: `rule` track, `progress` fill. A null [fraction] is the still, faded part-fill of LB2. */
@Composable
internal fun ProgressBar(fraction: Float?, label: String?, top: Dp = Spacing.space2) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val fill = AppTheme.extended.progress
    val semantics = if (label == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics {
            contentDescription = label
            progressBarRangeInfo = fraction?.let { ProgressBarRangeInfo(it, 0f..1f) }
                ?: ProgressBarRangeInfo.Indeterminate
        }
    }
    Box(
        Modifier
            .padding(top = top)
            .fillMaxWidth()
            .height(ComponentDimens.progressBar)
            .clip(RoundedCornerShape(ComponentDimens.progressBar / 2))
            .background(track)
            .then(semantics),
    ) {
        val width = fraction ?: ComponentDimens.IMPORTING_FILL
        val color = if (fraction == null) fill.copy(alpha = ComponentDimens.IMPORTING_ALPHA) else fill
        Box(Modifier.fillMaxWidth(width.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
private fun Trailing(title: String, status: BookRowStatus) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (status) {
        is BookRowStatus.Listening, BookRowStatus.New -> Percent(
            status,
            Modifier.widthIn(min = ComponentDimens.percentMinWidth),
            TextAlign.End,
        )
        BookRowStatus.Finished -> Box(
            Modifier.widthIn(min = ComponentDimens.percentMinWidth),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(
                painterResource(AppIcon.Check.res),
                contentDescription = stringResource(R.string.book_row_finished),
                tint = muted,
                modifier = Modifier.size(ComponentDimens.iconButton),
            )
        }
        is BookRowStatus.Importing -> IconButton(onClick = status.onCancel) {
            Icon(
                painterResource(AppIcon.Close.res),
                stringResource(R.string.book_row_cancel_import, title),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        is BookRowStatus.Problem -> if (status.actionLabel != null) TextLinkButton(status.actionLabel, status.onAction)
    }
}

private fun BookRowStatus.showsPercent() = this is BookRowStatus.Listening || this == BookRowStatus.New

/** "41%" in `label`, muted. Silent: the progress bar already says "41% listened". */
@Composable
private fun Percent(status: BookRowStatus, modifier: Modifier, align: TextAlign = TextAlign.Start) = Text(
    "${(status as? BookRowStatus.Listening)?.percent ?: 0}%",
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = align,
    modifier = modifier.clearAndSetSemantics {},
)

/**
 * White letter or icon on `cover-1`/`cover-4`, dark on `cover-2`/`cover-3`. Decorative. 48 x 60 dp in
 * the book row; the mini player passes its own 36 x 48 dp size.
 */
@Composable
internal fun CoverTile(
    cover: BookCover,
    modifier: Modifier = Modifier.size(ComponentDimens.coverWidth, ComponentDimens.coverHeight),
) {
    val x = AppTheme.extended
    val (ground, ink) = when (cover.index.mod(COVER_COUNT)) {
        0 -> x.cover1 to x.onDeep
        1 -> x.cover2 to x.onCoral
        2 -> x.cover3 to x.onCoral
        else -> x.cover4 to x.onDeep
    }
    Box(
        modifier
            .background(ground, MaterialTheme.shapes.small)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        when (cover) {
            is BookCover.Letter -> {
                // A fixed-size decoration: the letter keeps its size at any font scale.
                val size = with(LocalDensity.current) { ComponentDimens.coverLetter.toSp() }
                Text(cover.letter.uppercase(), color = ink, fontSize = size, fontWeight = FontWeight.W800)
            }
            is BookCover.Symbol -> Icon(
                painterResource(cover.icon.res),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(ComponentDimens.iconButton),
            )
        }
    }
}

/** `paper-raised` ground with a 1 dp `rule` line under it (ar.css .row.current). */
private const val PERCENT = 100f
private const val COVER_COUNT = 4
private const val TWO_LINE_TITLE_SCALE = 1.5f
