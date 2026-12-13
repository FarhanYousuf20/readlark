// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("MatchingDeclarationName") // the screen and its UiState live together, as in LoadingScreen.kt

package com.publicshare.readlark.ui.screens.shared

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.EmptyState
import com.publicshare.readlark.ui.theme.Spacing

/** SH2: one line of copy under a muted icon. No illustrations. */
data class EmptyUiState(
    @param:StringRes val title: Int,
    val icon: AppIcon,
    @param:StringRes val message: Int,
)

/** ST3 Diagnostics with nothing logged (F10, SH2). */
val DiagnosticsEmpty = EmptyUiState(R.string.diagnostics_title, AppIcon.Info, R.string.diagnostics_empty)

/**
 * SH2 Empty states, the quiet form: the screen's app bar with Back, then the icon and line centred
 * a little above the middle. Screens whose empty state has a next action (LB1) use the welcome form
 * of [EmptyState] in their own layout.
 */
@Composable
fun EmptyScreen(state: EmptyUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(state.title), onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = Spacing.space8, end = Spacing.space8, bottom = ComponentDimens.emptyLift),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(state.icon, stringResource(state.message))
        }
    }
}
