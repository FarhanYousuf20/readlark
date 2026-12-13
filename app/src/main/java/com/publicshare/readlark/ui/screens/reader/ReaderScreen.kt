// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import com.publicshare.readlark.ui.components.SCREEN_TITLE_TAG
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.Banner
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.IconSegment
import com.publicshare.readlark.ui.components.IconSegmentedSwitch
import com.publicshare.readlark.ui.components.OfferBanner
import com.publicshare.readlark.ui.components.PageError
import com.publicshare.readlark.ui.components.PageFrame
import com.publicshare.readlark.ui.components.PlayButtonState
import com.publicshare.readlark.ui.components.PlayerActions
import com.publicshare.readlark.ui.components.PlayerCard
import com.publicshare.readlark.ui.components.TopBarIconButton
import com.publicshare.readlark.ui.components.ValueChip
import com.publicshare.readlark.ui.screens.onboarding.FirstRunActions
import com.publicshare.readlark.ui.screens.onboarding.FirstRunCard
import com.publicshare.readlark.ui.screens.onboarding.FirstRunCardView
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/** RD1 page view or RD2 text view (the segmented switch in the bar). */
enum class ReaderView { Page, Text }

/** What the page area shows (F07): the page, or the inline error after [failures] tries in a row. */
sealed interface ReaderPage {
    data object Shown : ReaderPage

    data class Failed(val failures: Int) : ReaderPage
}

/**
 * The player card's words, already formatted by the caller: the scrubber [position] 0–1 and its
 * spoken form, the times row, the chips' values, and PL6's [status] line (null when there is none).
 */
@Immutable
data class ReaderPlayer(
    val position: Float,
    val positionDescription: String,
    val elapsed: String,
    val chapter: String,
    val remaining: String,
    val playState: PlayButtonState,
    val speed: String,
    val speedDescription: String,
    val voice: String,
    val timer: String?,
    val timerDescription: String?,
    val status: String? = null,
    /** Why Play is off (the scan-only book, E-IMP-04); null while it can play. */
    val playDisabledReason: String? = null,
)

/**
 * RD1 and RD2: the book [title], [location] ("Chapter 4 · Page 128"), which [view], the [page]
 * state, the scan banner's [banner] (already worded, the first sentence in bold), the text view's
 * [text], PL6's long-wait [offer] (F04, null when there is none), F11's [firstRun] card (the
 * natural voice offer or its download) and the player.
 */
@Immutable
data class ReaderUiState(
    val title: String,
    val location: String,
    val view: ReaderView = ReaderView.Page,
    val page: ReaderPage = ReaderPage.Shown,
    val banner: AnnotatedString? = null,
    val bannerKind: BannerKind = BannerKind.Warning,
    val bannerRaised: Boolean = false,
    val text: ReaderTextState? = null,
    val offer: Boolean = false,
    val firstRun: FirstRunCard? = null,
    val player: ReaderPlayer,
)

/** RD1 and RD2 events; none of them starts playback by itself (I5): the caller decides. */
@Immutable
data class ReaderActions(
    val onBack: () -> Unit = {},
    val onView: (ReaderView) -> Unit = {},
    val onMore: () -> Unit = {},
    /** RD2: the overflow menu's Text size. */
    val onTextSize: () -> Unit = {},
    val onRetryPage: () -> Unit = {},
    val onSpeed: () -> Unit = {},
    val onVoice: () -> Unit = {},
    val onTimer: () -> Unit = {},
    val onChapters: () -> Unit = {},
    val onSentence: (Int) -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onSwitchVoice: () -> Unit = {},
    val onNotNow: () -> Unit = {},
    val firstRun: FirstRunActions = FirstRunActions(),
    val player: PlayerActions = PlayerActions({}, {}, {}, {}, {}, {}, {}, {}),
)

/** RD2 text size sheet events: a new size (applied live behind the sheet), Reset, and Done. */
@Immutable
data class TextSizeEvents(
    val onSize: (Int) -> Unit,
    val onReset: () -> Unit,
    val onDone: () -> Unit,
)

/** From this many failed renders in a row, the page error suggests Text view (RD1-error). */
const val PAGE_FAILURES_SUGGEST_TEXT = 3

/** The long-wait offer never takes more than this share of the space above the card. */
private const val OFFER_MAX_SHARE = 0.6f

/**
 * RD1 Reader, page view (F07): Back, the title and location, the view switch and More options; the
 * PDF page in its frame, drawn by [page] (the rendered page with its highlight); the scan banner
 * when there is one; then the player card above the navigation bar. A page that cannot be drawn
 * shows [PageError] in its place, and the audio goes on (I11). In Text view (RD2) the cleaned
 * text takes the page's place, above the card, so the card never covers the highlight.
 */
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    actions: ReaderActions,
    modifier: Modifier = Modifier,
    snackbar: @Composable BoxScope.() -> Unit = {},
    textList: LazyListState = rememberLazyListState(),
    page: @Composable BoxScope.() -> Unit = {},
) {
    ContentColumn(modifier.fillMaxSize(), Modifier.fillMaxHeight()) {
        ReaderTopBar(state, actions)
        // Everything between the bar and the card gives way first, so the card always shows whole.
        BoxWithConstraints(Modifier.weight(1f)) {
            val offerMax = maxHeight * OFFER_MAX_SHARE
            Column(Modifier.fillMaxSize()) {
                val text = state.text
                if (state.view == ReaderView.Text && text != null) {
                    val playing = state.player.playState == PlayButtonState.Pause ||
                        state.player.playState == PlayButtonState.Preparing
                    ReaderTextView(text, playing, actions.onSentence, actions.onCopy, Modifier.weight(1f), textList)
                } else {
                    PageView(state, actions, page)
                }
                if (state.offer) LongWaitOffer(actions, offerMax)
                state.firstRun?.let { FirstRunSlot(it, actions.firstRun, offerMax) }
            }
            // Snackbars sit just above the player card, so they never cover the controls (F11 step 8).
            Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.space3)) { snackbar() }
        }
        ReaderPlayerCard(state.player, actions)
    }
}

@Composable
private fun ColumnScope.PageView(state: ReaderUiState, actions: ReaderActions, page: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space1),
    ) {
        PageFrame(Modifier.fillMaxSize()) {
            when (val p = state.page) {
                ReaderPage.Shown -> page()
                is ReaderPage.Failed -> PageError(
                    stringResource(
                        if (p.failures >= PAGE_FAILURES_SUGGEST_TEXT) {
                            R.string.page_error_repeated
                        } else {
                            R.string.page_error
                        },
                    ),
                    stringResource(R.string.action_try_again),
                    actions.onRetryPage,
                )
            }
        }
    }
    if (state.banner != null) {
        Banner(
            state.banner,
            state.bannerKind,
            Modifier.padding(start = Spacing.space3, end = Spacing.space3, top = Spacing.space2),
            raised = state.bannerRaised,
        )
    }
}

/**
 * PL6: F04's one-tap offer of the faster voice after repeated long waits. At most [maxHeight]
 * (the page keeps the rest); at large text it scrolls inside that, so both buttons stay reachable.
 */
@Composable
private fun LongWaitOffer(actions: ReaderActions, maxHeight: Dp) {
    OfferBanner(
        stringResource(R.string.long_wait_offer),
        stringResource(R.string.action_switch),
        actions.onSwitchVoice,
        stringResource(R.string.action_not_now),
        actions.onNotNow,
        Modifier
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.space3, end = Spacing.space3, top = Spacing.space2),
    )
}

/** F11's first-run card, held to [maxHeight] and scrolling inside it, like the PL6 offer. */
@Composable
private fun FirstRunSlot(card: FirstRunCard, actions: FirstRunActions, maxHeight: Dp) {
    FirstRunCardView(
        card,
        actions,
        Modifier
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.space3, end = Spacing.space3, top = Spacing.space2),
    )
}

@Composable
private fun ReaderPlayerCard(player: ReaderPlayer, actions: ReaderActions) {
    PlayerCard(
        player.position,
        player.positionDescription,
        player.elapsed,
        player.chapter,
        player.remaining,
        player.playState,
        actions.player,
        Modifier
            .navigationBarsPadding()
            .padding(start = Spacing.space3, end = Spacing.space3, top = Spacing.space3),
        status = player.status,
        playDisabledReason = player.playDisabledReason,
    ) {
        ValueChip(player.speed, player.speedDescription, actions.onSpeed, onDeep = true)
        ValueChip(
            player.voice,
            stringResource(R.string.voice_chip_description, player.voice),
            actions.onVoice,
            icon = AppIcon.GraphicEq,
            onDeep = true,
        )
        // Off: the moon alone (F08), as at the end of the book, where a running timer is cleared (PL2).
        ValueChip(
            player.timer.orEmpty(),
            player.timerDescription ?: player.timer ?: stringResource(R.string.timer_chip_off),
            actions.onTimer,
            icon = AppIcon.Bedtime,
            onDeep = true,
            tabularDigits = true,
        )
        ValueChip(
            "",
            stringResource(R.string.reader_chapters),
            actions.onChapters,
            icon = AppIcon.FormatListBulleted,
            onDeep = true,
        )
    }
}

/**
 * The Reader's bar (RD1 `.appbar`): Back to library, the title (`label`, one line, a heading) over
 * the location (muted `caption`), the Page and Text view switch, then More options.
 */
@Composable
private fun ReaderTopBar(state: ReaderUiState, actions: ReaderActions) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = Dimens.appBarHeight)
            .padding(start = Spacing.space1, end = Spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopBarIconButton(AppIcon.ArrowBack, stringResource(R.string.reader_back), actions.onBack)
        Column(Modifier.weight(1f).padding(end = Spacing.space2)) {
            Text(
                state.title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }.testTag(SCREEN_TITLE_TAG),
            )
            Text(state.location, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        IconSegmentedSwitch(
            listOf(
                IconSegment(AppIcon.Description, stringResource(R.string.reader_page_view)),
                IconSegment(AppIcon.Notes, stringResource(R.string.reader_text_view)),
            ),
            selected = state.view.ordinal,
            onSelect = { actions.onView(ReaderView.entries[it]) },
            groupLabel = stringResource(R.string.reader_view_group),
        )
        ReaderOverflow(actions)
    }
}

/** U4 RD2: the overflow holds Text size (Chapters joins it in v1.1). */
@Composable
private fun ReaderOverflow(actions: ReaderActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TopBarIconButton(AppIcon.MoreVert, stringResource(R.string.action_more), {
            actions.onMore()
            open = true
        })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.sheet_text_size)) },
                onClick = {
                    open = false
                    actions.onTextSize()
                },
            )
        }
    }
}
