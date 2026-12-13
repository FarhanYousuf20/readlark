// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppSnackbar
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.components.CoverTile
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.components.SheetSurface
import com.publicshare.readlark.ui.screens.library.BookActionsContent
import com.publicshare.readlark.ui.screens.library.BookActionsEvents
import com.publicshare.readlark.ui.screens.library.BookActionsUiState
import com.publicshare.readlark.ui.screens.library.RenameCard
import com.publicshare.readlark.ui.screens.library.BookDetailsContent
import com.publicshare.readlark.ui.screens.library.BookDetailsUiState
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryBook
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.theme.Spacing

/**
 * LB2 rows in the mockup's order, with F01's row copy: one import copying ("Adding…", still bar),
 * one reading pages (a real fill, 24 of 312). A failed import's row is removed (F01; the mockup's
 * failed row with Remove is not built: B1 wins).
 */
@Composable
private fun importingBooks(): List<LibraryBook> = listOf(
    LibraryBook(
        "fake-field-notes", "Field Notes on Rivers", stringResource(R.string.import_adding),
        BookCover.Letter('F', 0), BookRowStatus.Importing(null) {},
    ),
    LibraryBook(
        "fake-quiet-engine", "The Quiet Engine", stringResource(R.string.import_reading_pages),
        BookCover.Letter('Q', 1), BookRowStatus.Importing(READ_FRACTION) {},
    ),
)

private const val READ_FRACTION = 24f / 312f // the mockup's "24 of 312"

/** LB2: imports run as rows in the Library; a failed one loses its row and says so in a snackbar (E-IMP-03). */
@Composable
internal fun ImportingDemo(failedSnackbar: Boolean) {
    Box(Modifier.fillMaxSize()) {
        LibraryScreen(fakeLibrary.copy(books = importingBooks()), LibraryActions())
        if (failedSnackbar) {
            AppSnackbar(
                stringResource(R.string.error_imp_03),
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2),
                stringResource(R.string.action_try_again),
            )
        }
    }
}

/** LB4 and LB5 draw over the mockup's four books, behind the scrim; TalkBack cannot reach them. */
@Composable
private fun ScrimOver(alignment: Alignment, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.clearAndSetSemantics {}) { LibraryBackdrop() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim), contentAlignment = alignment) {
            content()
        }
    }
}

internal val fakeActions = BookActionsUiState(
    "fake-quiet-engine", "The Quiet Engine", "312 pages · 4.2 MB · added 1 Dec", BookCover.Letter('Q', 0),
)

/** LB4: the Book actions sheet for the playing book. */
@Composable
internal fun BookActionsDemo() {
    ScrimOver(Alignment.BottomCenter) {
        SheetSurface(
            fakeActions.title,
            stringResource(R.string.action_close),
            {},
            supporting = fakeActions.meta,
            leading = { CoverTile(fakeActions.cover) },
        ) { BookActionsContent(BookActionsEvents()) }
    }
}

/** LB4 Details: F02's rows (pages, size, cache, added) plus the LB4 spec's file name and text found. */
@Composable
internal fun BookDetailsDemo() {
    val rows = listOf(
        stringResource(R.string.book_details_file) to "the-quiet-engine.pdf",
        stringResource(R.string.book_details_pages) to "312",
        stringResource(R.string.book_details_text_found) to
            stringResource(R.string.book_details_text_found_value, BOOK_PAGES, BOOK_PAGES),
        stringResource(R.string.book_details_size) to "4.2 MB",
        stringResource(R.string.book_details_cache) to "46 MB",
        stringResource(R.string.book_details_added) to "1 Dec 2026",
    )
    ScrimOver(Alignment.BottomCenter) {
        SheetSurface(
            fakeActions.title,
            stringResource(R.string.action_close),
            {},
            supporting = stringResource(R.string.book_details_caption),
        ) { BookDetailsContent(BookDetailsUiState(fakeActions.title, rows)) }
    }
}

/** LB5: confirm before removing (F02 words); [removing] shows the button's progress. */
@Composable
internal fun RemoveDemo(removing: Boolean) {
    ScrimOver(Alignment.Center) {
        DialogCard(
            title = stringResource(R.string.remove_title, fakeActions.title),
            message = stringResource(R.string.remove_message, REMOVE_MB),
            confirmLabel = stringResource(R.string.action_remove),
            onConfirm = {},
            onDismiss = {},
            modifier = Modifier.padding(horizontal = Spacing.space6),
            icon = AppIcon.Delete,
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = true,
            busy = removing,
        )
    }
}

private const val REMOVE_MB = 46 // LB5 mockup: "frees 46 MB"
private const val BOOK_PAGES = 312 // "312 pages"

/** LB4 Rename (P4-05; no mockup): the dialog over the four books, prefilled, or over the limit. */
@Composable
internal fun RenameDemo(over: Boolean) {
    val longer = " " + "and the Long Winter of the River Town ".repeat(RENAME_REPEAT)
    val text = if (over) fakeActions.title + longer else fakeActions.title
    ScrimOver(Alignment.Center) {
        RenameCard(text, {}, {}, {}, Modifier.padding(horizontal = Spacing.space6))
    }
}

private const val RENAME_REPEAT = 4
