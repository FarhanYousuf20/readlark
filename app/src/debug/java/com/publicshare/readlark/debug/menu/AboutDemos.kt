// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppSnackbar
import com.publicshare.readlark.ui.screens.settings.AboutActions
import com.publicshare.readlark.ui.screens.settings.AboutScreen
import com.publicshare.readlark.ui.theme.Spacing

/** ST4-about: the mockup's version. */
internal const val ABOUT_VERSION = "1.0.0"

/** ST4: a link tapped with no browser on the phone (F10). */
@Composable
internal fun AboutNoBrowserDemo() {
    Box(Modifier.fillMaxSize()) {
        AboutScreen(ABOUT_VERSION, AboutActions())
        AppSnackbar(
            stringResource(R.string.error_no_browser),
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2),
        )
    }
}
