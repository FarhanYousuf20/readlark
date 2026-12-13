// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.screens.library.LibraryBook
import com.publicshare.readlark.ui.screens.library.LibraryUiState

/** The four books of the LB1 and SH3 mockups, in their words; debug builds only. */
internal val fakeBooks = listOf(
    LibraryBook(
        "fake-quiet-engine", "The Quiet Engine", "Playing · 312 pages · today",
        BookCover.Letter('Q', 0), BookRowStatus.Listening(41), current = true,
    ),
    LibraryBook(
        "fake-field-notes", "Field Notes on Rivers", "Finished · 88 pages · 3 days ago",
        BookCover.Letter('F', 1), BookRowStatus.Finished,
    ),
    LibraryBook(
        "fake-quarterly", "Quarterly report Q3", "Pasted text · 12,400 characters · new",
        BookCover.Symbol(AppIcon.ContentPaste, 2), BookRowStatus.New,
    ),
    LibraryBook(
        "fake-scanned", "Scanned contract", "",
        BookCover.Letter('S', 3), BookRowStatus.Problem("No readable text: looks like a scan", danger = false),
    ),
)

internal val fakeLibrary = LibraryUiState(books = fakeBooks, voiceName = "Natural")

/**
 * [content] at [scale] with Android 14's non-linear font scaling (large text grows less than small
 * text), as the LB1-font200 mockup is drawn. The goldens' Font200 variant stays linear: that is
 * what Android 9 to 13 do, and it is the harder case.
 */
@Composable
internal fun NonLinearFontScale(scale: Float, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val current = LocalConfiguration.current
    val density = remember(context, current, scale) {
        val config = Configuration(current).apply { fontScale = scale }
        Density(context.createConfigurationContext(config))
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}
