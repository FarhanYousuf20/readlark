// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.PressedOverlay
import com.publicshare.readlark.ui.theme.Spacing
import com.publicshare.readlark.ui.theme.untrimmed

/** One third-party component: its [name], its [licence]'s short name, and the licence's full [text]. */
@Immutable
data class LicenceEntry(val id: String, val name: String, val licence: String, val text: String)

/**
 * ST5 Licences (F10): every third-party component and its licence, generated at build time plus
 * the hand-kept model and font entries. Each row opens [LicenceScreen].
 */
@Composable
fun LicencesScreen(
    entries: List<LicenceEntry>,
    onOpen: (LicenceEntry) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.licences_title), onBack = onBack)
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
            items(entries, key = { it.id }) { entry -> LicenceRow(entry) { onOpen(entry) } }
        }
    }
}

/** A row as drawn: the name in `body` over the licence in muted `caption`; the whole row opens it. */
@Composable
private fun LicenceRow(entry: LicenceEntry, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val open = stringResource(R.string.licence_open_description)
    PressedOverlay(colors.onBackground) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = open, role = Role.Button, onClick = onClick)
                .heightIn(min = ComponentDimens.listRowMinHeight)
                .padding(horizontal = Spacing.space4, vertical = Spacing.space2),
        ) {
            Text(entry.name, style = MaterialTheme.typography.bodyMedium.untrimmed(), color = colors.onBackground)
            Text(entry.licence, style = MaterialTheme.typography.bodySmall.untrimmed(), color = colors.onSurfaceVariant)
        }
    }
}

/**
 * ST5 licence detail: the component in the bar, its licence's name, then the full text to
 * scroll and select.
 */
@Composable
fun LicenceScreen(entry: LicenceEntry, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    ContentColumn(modifier.fillMaxSize().background(colors.background), Modifier.fillMaxHeight()) {
        AppTopBar(entry.name, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.space4, end = Spacing.space4, bottom = Spacing.space4),
        ) {
            Text(entry.licence, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            SelectionContainer(Modifier.padding(top = Spacing.space3)) {
                Text(entry.text, style = MaterialTheme.typography.bodySmall, color = colors.onBackground)
            }
        }
    }
}
