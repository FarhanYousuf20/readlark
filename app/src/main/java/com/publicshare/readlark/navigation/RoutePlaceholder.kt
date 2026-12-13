// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.OutlineButton
import com.publicshare.readlark.ui.theme.Spacing

/** Tag of the placeholder's title, read by the e2e tests through `testTagsAsResourceId`. */
const val ROUTE_TITLE_TAG = com.publicshare.readlark.ui.components.SCREEN_TITLE_TAG

/** Filler rows, so every route has a list to scroll and restore (P2-03). Phase 3 drops them. */
const val PLACEHOLDER_ROWS = 40

/**
 * What a route shows until Phase 3 builds its screen: its title as a heading, a button per way
 * out (P2-01), then filler rows. The list scrolls with [listState], which the route keeps in its
 * SavedStateHandle so the position survives process death.
 */
@Composable
fun RoutePlaceholder(
    @StringRes title: Int,
    links: List<PlaceholderLink>,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    ContentColumn(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .semantics { testTagsAsResourceId = true },
    ) {
        Column(Modifier.safeDrawingPadding()) {
            // Fixed above the list, like a top app bar: the route stays named however far it scrolls.
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space4)
                    .semantics { heading() }
                    .testTag(ROUTE_TITLE_TAG),
            )
            PlaceholderList(links, listState)
        }
    }
}

@Composable
private fun PlaceholderList(links: List<PlaceholderLink>, listState: LazyListState) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(Spacing.space4),
        verticalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        item {
            Text(
                stringResource(R.string.placeholder_not_built),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(links) { OutlineButton(stringResource(it.label), it.onClick) }
        items((1..PLACEHOLDER_ROWS).toList()) { n ->
            Text(
                stringResource(R.string.placeholder_row, n),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
