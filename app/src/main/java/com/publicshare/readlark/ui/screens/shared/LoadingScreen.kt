// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.shared

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.SkeletonRow
import com.publicshare.readlark.ui.theme.Spacing
import kotlinx.coroutines.delay

/** F02 "Loading": 3 skeleton rows (owner, 4 Dec 2026: F02's count, not the mockup's 4). */
const val SKELETON_ROWS = 3

/** SH1: the rows appear only if loading lasts longer than this, so a fast load never flashes. */
const val SKELETON_DELAY_MS = 150L

/**
 * SH1 Loading. [rowsVisible] is false for the first [SKELETON_DELAY_MS], when only the title shows.
 * [rowsLabel] is what TalkBack says for the rows.
 */
data class LoadingUiState(
    @param:StringRes val title: Int,
    @param:StringRes val rowsLabel: Int,
    val rowsVisible: Boolean,
)

/** The Library while its database opens (SH1, F02 "Loading"). */
val LibraryLoading = LoadingUiState(R.string.library_title, R.string.library_loading, rowsVisible = true)

/** SH1 Loading: the screen's app bar, then skeleton rows in the shape of its list. Static (no shimmer). */
@Composable
fun LoadingScreen(state: LoadingUiState, modifier: Modifier = Modifier) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppTopBar(stringResource(state.title))
        if (state.rowsVisible) {
            val label = stringResource(state.rowsLabel)
            Column(
                Modifier
                    .padding(horizontal = Spacing.space3)
                    .clearAndSetSemantics { contentDescription = label },
            ) {
                repeat(SKELETON_ROWS) { SkeletonRow(raised = it == 0) }
            }
        }
    }
}

/** [LoadingScreen] with the SH1 timing: title at once, rows after [SKELETON_DELAY_MS]. */
@Composable
fun DelayedLoadingScreen(state: LoadingUiState, modifier: Modifier = Modifier) {
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SKELETON_DELAY_MS)
        waited = true
    }
    LoadingScreen(state.copy(rowsVisible = waited), modifier)
}
