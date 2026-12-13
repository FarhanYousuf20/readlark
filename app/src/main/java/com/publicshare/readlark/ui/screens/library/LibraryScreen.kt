// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.LocalBottomClearance
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRow
import com.publicshare.readlark.ui.components.BannerKind
import com.publicshare.readlark.ui.components.Banner
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.DonationCard
import com.publicshare.readlark.ui.components.EmptyState
import com.publicshare.readlark.ui.components.ExtendedFab
import com.publicshare.readlark.ui.components.OutlineButton
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.components.TextLinkButton
import com.publicshare.readlark.ui.components.TopBarIconButton
import com.publicshare.readlark.ui.components.ValueChip
import com.publicshare.readlark.ui.screens.shared.DelayedLoadingScreen
import com.publicshare.readlark.ui.screens.shared.LibraryLoading
import com.publicshare.readlark.ui.theme.Spacing

/** One row of the Library (F02): what [BookRow] shows, plus the book it opens. */
data class LibraryBook(
    val docSha: String,
    val title: String,
    val meta: String,
    val cover: BookCover,
    val status: BookRowStatus,
    val current: Boolean = false,
    /** F02 "File not found": the row is dimmed. */
    val dimmed: Boolean = false,
)

/**
 * LB1 Library. [books] are already sorted last read first (F02). [voiceName] is the voice chip's
 * value; null hides the chip, as on the empty Library (LB1-empty).
 */
data class LibraryUiState(
    val loading: Boolean = false,
    val books: List<LibraryBook> = emptyList(),
    val voiceName: String? = null,
    val donationCard: Boolean = false,
    val firstImport: FirstImport? = null,
)

/** F11 step 3: the banner under the first book while it imports, or the scan case's sample offer. */
enum class FirstImport { Reading, Scan }

/** Everything the Library can ask for. None of them starts playback (I5). */
data class LibraryActions(
    val onOpenBook: (docSha: String) -> Unit = {},
    val onBookActions: (docSha: String) -> Unit = {},
    val onAddPdf: () -> Unit = {},
    val onPasteText: () -> Unit = {},
    val onTrySample: () -> Unit = {},
    val onVoice: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onSupport: () -> Unit = {},
    val onNoThanks: () -> Unit = {},
)

/**
 * LB1 Library: the app bar (voice chip, Settings, More options), then the books or the welcome
 * empty state. The mini player is docked below by `MiniPlayerHost`, not drawn here.
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    if (state.loading) {
        DelayedLoadingScreen(LibraryLoading, modifier)
        return
    }
    ContentColumn(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        Modifier.fillMaxHeight(),
    ) {
        LibraryTopBar(state.voiceName.takeIf { state.books.isNotEmpty() }, actions)
        if (state.books.isEmpty()) {
            LibraryEmpty(actions, Modifier.weight(1f))
        } else {
            Box(Modifier.weight(1f)) {
                BookList(
                    state.books,
                    actions,
                    countLine = true,
                    bottomRoom = true,
                    donationCard = state.donationCard,
                    firstImport = state.firstImport,
                    listState = listState,
                )
                AddPdfButton(actions.onAddPdf, Modifier.align(Alignment.BottomEnd))
            }
        }
    }
}

/** At large font sizes the chip has no room in the bar, so it moves into the overflow menu (LB1-font200). */
private const val VOICE_CHIP_MAX_SCALE = 1.3f

/** The Library's app bar. Also the backdrop of the SH3 mockups. */
@Composable
fun LibraryTopBar(voiceName: String?, actions: LibraryActions) {
    val chipInBar = voiceName != null && LocalDensity.current.fontScale < VOICE_CHIP_MAX_SCALE
    AppTopBar(stringResource(R.string.library_title)) {
        if (chipInBar) {
            ValueChip(
                voiceName.orEmpty(),
                stringResource(R.string.voice_chip_description, voiceName.orEmpty()),
                actions.onVoice,
                icon = AppIcon.GraphicEq,
            )
        }
        TopBarIconButton(AppIcon.Settings, stringResource(R.string.action_settings), actions.onSettings)
        OverflowMenu(voiceName.takeUnless { chipInBar }, actions)
    }
}

/** F02 Copy: the overflow holds Paste text and Settings, plus the voice when the chip is hidden. */
@Composable
private fun OverflowMenu(voiceName: String?, actions: LibraryActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TopBarIconButton(AppIcon.MoreVert, stringResource(R.string.action_more), { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            val item = @Composable { label: String, onClick: () -> Unit ->
                DropdownMenuItem(
                    text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
            if (voiceName != null) item(stringResource(R.string.menu_voice, voiceName), actions.onVoice)
            item(stringResource(R.string.action_paste_text), actions.onPasteText)
            item(stringResource(R.string.action_settings), actions.onSettings)
        }
    }
}

/**
 * The rows, last read first, 12 dp in from the edges with a faded rule between them. [countLine]
 * adds "4 documents · last read first" above; [bottomRoom] leaves space under the last row for
 * the Add PDF button. [donationCard] puts the one-time SH5 card first.
 */
@Composable
fun BookList(
    books: List<LibraryBook>,
    actions: LibraryActions,
    countLine: Boolean,
    bottomRoom: Boolean,
    donationCard: Boolean = false,
    firstImport: FirstImport? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val rule = MaterialTheme.colorScheme.outlineVariant.copy(alpha = ComponentDimens.DIVIDER_ALPHA)
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(
            start = Spacing.space3,
            end = Spacing.space3,
            bottom = if (bottomRoom) ComponentDimens.fabHeight + Spacing.space8 else Spacing.space4,
        ),
    ) {
        if (donationCard) {
            item(key = "donation") {
                DonationCard(
                    actions.onSupport,
                    actions.onNoThanks,
                    Modifier.padding(top = Spacing.space1, bottom = Spacing.space2),
                )
            }
        }
        if (countLine) {
            item(key = "count") {
                Text(
                    pluralStringResource(R.plurals.library_count, books.size, books.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.space1, end = Spacing.space1, bottom = Spacing.space1),
                )
            }
        }
        itemsIndexed(books, key = { _, book -> book.docSha }) { index, book ->
            Column {
                if (index > 0) {
                    HorizontalDivider(Modifier.padding(horizontal = Spacing.space3), ComponentDimens.hairline, rule)
                }
                BookRow(
                    book.title,
                    book.meta,
                    book.cover,
                    book.status,
                    onClick = { actions.onOpenBook(book.docSha) },
                    onLongClick = { actions.onBookActions(book.docSha) },
                    current = book.current,
                    dimmed = book.dimmed,
                )
            }
        }
        if (firstImport != null) item(key = "first-import") { FirstImportBanner(firstImport, actions.onTrySample) }
    }
}

/** F11: under the first book, what happens next; for a scan, the sample instead (F11-AT07). */
@Composable
private fun FirstImportBanner(firstImport: FirstImport, onTrySample: () -> Unit) {
    val modifier = Modifier.padding(start = Spacing.space1, end = Spacing.space1, top = Spacing.space4)
    when (firstImport) {
        FirstImport.Reading -> Banner(stringResource(R.string.first_import_hint), BannerKind.Info, modifier)
        FirstImport.Scan -> Banner(
            stringResource(R.string.first_import_scan),
            BannerKind.Info,
            modifier,
            actionLabel = stringResource(R.string.action_try_sample),
            onAction = onTrySample,
        )
    }
}

/**
 * Add PDF, 16 dp from the end edge. Above the mini player it sits 4 dp over the card (LB1 mockup:
 * bottom 112 px); without one, 16 dp above the navigation bar.
 */
@Composable
private fun AddPdfButton(onClick: () -> Unit, modifier: Modifier) {
    val docked = LocalBottomClearance.current.height.value > 0f
    ExtendedFab(
        stringResource(R.string.action_add_pdf),
        AppIcon.Add,
        onClick,
        modifier
            .navigationBarsPadding()
            .padding(end = Spacing.space4, bottom = if (docked) Spacing.space1 else Spacing.space4),
    )
}

/** F02 Empty, LB1-empty: the welcome form of SH2 with Add PDF, Paste text and Try the sample. */
@Composable
private fun LibraryEmpty(actions: LibraryActions, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = Spacing.space6, end = Spacing.space6, bottom = ComponentDimens.emptyLift),
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            AppIcon.GraphicEq,
            stringResource(R.string.library_empty_body),
            title = stringResource(R.string.library_empty_title),
        ) {
            PrimaryButton(
                stringResource(R.string.action_add_pdf),
                actions.onAddPdf,
                Modifier.fillMaxWidth(),
                icon = AppIcon.Add,
            )
            OutlineButton(
                stringResource(R.string.action_paste_text),
                actions.onPasteText,
                Modifier.fillMaxWidth(),
                icon = AppIcon.ContentPaste,
            )
            TextLinkButton(
                stringResource(R.string.action_try_sample),
                actions.onTrySample,
                Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
