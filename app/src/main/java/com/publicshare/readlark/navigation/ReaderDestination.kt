// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.screens.onboarding.FirstRunActions
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.publicshare.readlark.ui.screens.reader.ReaderUiState
import androidx.compose.ui.text.AnnotatedString
import com.publicshare.readlark.ui.screens.reader.scanPageBanner
import com.publicshare.readlark.ui.screens.reader.ReaderScan
import com.publicshare.readlark.ui.screens.reader.SentencePlace
import com.publicshare.readlark.ui.screens.reader.ReaderPagesSource
import com.publicshare.readlark.ui.screens.reader.ReaderPages
import com.publicshare.readlark.ui.screens.reader.PageGeometry
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.publicshare.readlark.R
import com.publicshare.readlark.playback.Move
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.components.PlayerActions
import com.publicshare.readlark.ui.components.ValueChip
import com.publicshare.readlark.ui.components.rememberReducedMotion
import com.publicshare.readlark.ui.screens.reader.ReaderActions
import com.publicshare.readlark.ui.screens.reader.ReaderContent
import com.publicshare.readlark.ui.screens.reader.ReaderScreen
import com.publicshare.readlark.ui.screens.reader.ReaderView
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * RD1 and RD2 on the player (P4-08d, P4-10a): the player card and its chips, the view switch, the
 * text view on the spoken units with its highlight, tap and long-press to read, Copy, the speed and
 * text size sheets, and following the sentence. Every sheet survives process death (P2-03).
 */
internal fun NavGraphBuilder.readerDestination(nav: Navigator) {
    composable<Route.Reader> {
        val screen: ScreenStateViewModel = viewModel()
        val first = nav.controller.previousBackStackEntry == null
        LaunchedEffect(screen) { screen.seed(nav.startSheet.takeIf { first && nav.startRoute is Route.Reader }) }
        val reader = LocalScreenModels.current.reader()
        val book = LocalScreenModels.current.readerText()
        val state by reader.state.collectAsState()
        val view by book.view.collectAsState()
        val text by book.text.collectAsState()
        val content by book.content.collectAsState()
        val sheet by screen.sheet.collectAsState()
        val pages = LocalScreenModels.current.readerPages()
        val pageCount by pages.pageCount.collectAsState()
        val page by pages.page.collectAsState()
        val extracted by pages.extracted.collectAsState()
        val scanned by pages.scanned.collectAsState()
        val list = rememberLazyListState()
        val pager = rememberPagerState { pageCount }
        val reduced = rememberReducedMotion()
        val playing = state?.player?.playState.let { it == PlayButtonState.Pause || it == PlayButtonState.Preparing }
        val block = text?.current?.let(content::blockOf)?.takeIf { it >= 0 }
        val textOn = view == ReaderView.Text
        val textShown = { block != null && list.shows(block) }
        val followText = follow(list.interactionSource, block, textOn, playing, textShown) { instant ->
            block?.let { list.bringToTopThird(it, reduced || instant) }
        }
        val pageTarget = page.takeIf { pageCount > 0 }
        val pageShown = { pager.currentPage == page }
        val followPage = follow(pager.interactionSource, pageTarget, !textOn, playing, pageShown) { instant ->
            if (reduced || instant) pager.scrollToPage(page) else pager.animateScrollToPage(page)
        }
        val chip = if (view == ReaderView.Text) followText else followPage
        val scanBanner = scanBanner(pager.currentPage.takeIf { !textOn }, scanned, pageCount)
        // P6-01 (NFR-PERF-02): this screen recomposes on every player tick, so what it hands down is
        // remembered: new actions or a new page source each tick recomposed the pager and its pages
        // (8 to 16 ms frames on an R-budget phone). The sentence is read at draw time, so a new
        // sentence only redraws the highlight.
        val actions = remember(nav, screen, reader, book) { readerActions(nav, screen, reader, book) }
        val sentence = rememberUpdatedState(text?.current)
        val source = remember(pages, extracted, book, content) {
            pagesSource(pages, extracted, book, content) { sentence.value }
        }
        state?.let {
            ReaderScreen(
                it.copy(view = view, text = text).withBanner(scanBanner),
                actions,
                Modifier.background(MaterialTheme.colorScheme.background),
                snackbar = { if (chip.chip) BackToSentence(chip.back) },
                textList = list,
            ) {
                if (pageCount > 0) ReaderPages(pager, source)
            }
        }
        ReaderSheets(SheetRoute.decode(sheet), reader, book, text?.textSize ?: TEXT_SIZE_DEFAULT, screen::open)
    }
}

private fun readerActions(nav: Navigator, screen: ScreenStateViewModel, reader: ReaderModel, book: ReaderTextModel) =
    ReaderActions(
        onBack = { nav.controller.popBackStack() },
        onView = book::onView,
        onSpeed = { screen.open(SheetRoute.Speed) },
        onVoice = { nav.controller.navigate(Route.Voices) },
        onTimer = { screen.open(SheetRoute.SleepTimer) },
        onTextSize = { screen.open(SheetRoute.TextSize) },
        onSentence = book::onSentence,
        onCopy = book::onCopy,
        // F11 ON2: Download opens Voices until P5-05 wires the download itself (owner, 6 Dec 2026).
        firstRun = FirstRunActions(
            onDownload = reader::onDownloadNatural,
            onNotNow = reader::onNotNow,
            onCancelDownload = reader::onCancelDownload,
        ),
        player = PlayerActions(
            onPlayPause = reader::onPlayPause,
            onPreviousSentence = { reader.onMove(Move.PREVIOUS_SENTENCE) },
            onNextSentence = { reader.onMove(Move.NEXT_SENTENCE) },
            onPreviousParagraph = { reader.onMove(Move.PREVIOUS_PARAGRAPH) },
            onNextParagraph = { reader.onMove(Move.NEXT_PARAGRAPH) },
            onBack30 = reader::onBack30,
            onForward30 = reader::onForward30,
            onSeek = reader::onSeek,
        ),
    )

/** F07 auto-scroll: whether the chip shows, and what it does. */
private class Follow(val chip: Boolean, val back: () -> Unit)

/**
 * F07: a view follows the sentence (or its page) only when it would leave the screen; a drag by
 * the listener pauses that for [PAUSE_MS] and shows "Back to the sentence" until tapped or the time
 * passes. Only a finger drags: our own scrolls never count as the listener's. [target] changes when
 * the sentence moves; [shown] says it is already in view; [bring] scrolls to it. The first target
 * is always brought into view (opening the Reader at the saved sentence).
 */
@Composable
private fun follow(
    interactions: InteractionSource,
    target: Any?,
    active: Boolean,
    playing: Boolean,
    shown: () -> Boolean,
    /** Brings [target] into view; `instant` on opening, so the Reader never animates through the book (audit UI-20). */
    bring: suspend (instant: Boolean) -> Unit,
): Follow {
    val scope = rememberCoroutineScope()
    var chip by remember { mutableStateOf(false) }
    var pausedUntil by remember { mutableStateOf(0L) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(interactions) {
        interactions.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                pausedUntil = System.currentTimeMillis() + PAUSE_MS
                chip = true
            }
        }
    }
    // The chip lasts as long as the pause: every new drag starts both again (F07).
    LaunchedEffect(chip, pausedUntil) {
        if (chip) {
            delay((pausedUntil - System.currentTimeMillis()).coerceAtLeast(0))
            chip = false
        }
    }
    LaunchedEffect(target, active) {
        if (target == null || !active || System.currentTimeMillis() < pausedUntil) return@LaunchedEffect
        if (!shown() && (playing || first)) bring(first)
        first = false
    }
    return Follow(chip && active) {
        chip = false
        pausedUntil = 0L
        scope.launch { bring(false) }
    }
}

/** Puts [block] in the top third (F07); with animations off, a jump. */
private suspend fun LazyListState.bringToTopThird(block: Int, reduced: Boolean) {
    val third = layoutInfo.viewportSize.height / THIRD
    if (reduced) {
        scrollToItem(block)
        scrollBy(-third.toFloat())
    } else {
        animateScrollToItem(block)
        animateScrollBy(-third.toFloat())
    }
}

/** Whether [block] is wholly on screen. */
private fun LazyListState.shows(block: Int): Boolean = layoutInfo.visibleItemsInfo.any {
    it.index == block && it.offset >= 0 && it.offset + it.size <= layoutInfo.viewportEndOffset
}

/** F07's "Back to the sentence" chip, above the player card (the snackbar slot never covers it). */
@Composable
private fun BackToSentence(onClick: () -> Unit) {
    val label = stringResource(R.string.reader_back_to_sentence)
    ValueChip(label, label, onClick, icon = AppIcon.GraphicEq)
}

private const val PAUSE_MS = 5_000L
private const val THIRD = 3

/** The page view's data for this book: images and line boxes, the sentence's boxes, and tap to read. */
private fun pagesSource(
    pages: ReaderPageModel,
    extracted: Int,
    book: ReaderTextModel,
    content: ReaderContent,
    current: () -> Int?,
): ReaderPagesSource = ReaderPagesSource(
    image = pages::image,
    geometry = pages::geometry,
    extracted = extracted,
    highlight = { page -> current()?.let { content.anchors[it] }?.let { PageGeometry.highlight(page, it) }.orEmpty() },
    onTap = { page, fx, fy ->
        // F07: a tap on blank paper or a figure does nothing; on text, reading starts at its sentence.
        PageGeometry.charAt(page, fx, fy)?.let { char -> content.idAt(SentencePlace(page.index, char)) }
            ?.let(book::onSentence)
    },
)

/** RD1-scan: the banner when the page on screen ([page], null in the text view) is a scan. */
@Composable
private fun scanBanner(page: Int?, scanned: Set<Int>, pageCount: Int): AnnotatedString? =
    page?.let { ReaderScan.banner(it, scanned, pageCount) }?.let { scanPageBanner(it) }

/**
 * The book's own banner (E-IMP-04, a warning) comes before a page's; a scanned page's banner comes
 * before F11's first-run hint (an Info banner), which would otherwise hide that the page is skipped.
 */
private fun ReaderUiState.withBanner(page: AnnotatedString?): ReaderUiState = when {
    page == null -> this
    banner == null || bannerKind == BannerKind.Info ->
        copy(banner = page, bannerKind = BannerKind.Warning, bannerRaised = false)
    else -> this
}
