// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/** Tag of every screen's title; the e2e tests read it (as a resource id) to know which screen shows. */
const val SCREEN_TITLE_TAG = "route-title"

/**
 * DESIGN_SYSTEM.md › Top app bar (ar.css `.appbar`): below the status bar, at least 64 dp, the
 * title in `title-lg` as the screen's heading, 16 dp from the start edge, then [actions] (icon
 * buttons, 4 dp from the end edge). With [onBack] a 48 dp Back button comes first, 4 dp from the
 * start edge (SH2). The title wraps rather than clips at large font sizes.
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .heightIn(min = Dimens.appBarHeight)
            .padding(start = if (onBack == null) Dimens.screenMargin else Spacing.space1, end = Spacing.space1),
        horizontalArrangement = Arrangement.spacedBy(Spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) TopBarIconButton(AppIcon.ArrowBack, stringResource(R.string.action_back), onBack)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
                .testTag(SCREEN_TITLE_TAG),
        )
        actions()
    }
}

/**
 * DESIGN_SYSTEM.md › Top app bar: an icon action (ar.css `.iconbtn`): a 24 dp `ink` icon with a 48 dp
 * touch area and a spoken [contentDescription] (Back, Settings, More options).
 */
@Composable
fun TopBarIconButton(icon: AppIcon, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(painterResource(icon.res), contentDescription, tint = MaterialTheme.colorScheme.onBackground)
    }
}
