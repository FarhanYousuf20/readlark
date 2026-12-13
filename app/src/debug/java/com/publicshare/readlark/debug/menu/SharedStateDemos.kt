// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.screens.library.BookList
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryTopBar
import com.publicshare.readlark.ui.theme.Spacing

/** The Library the SH3 mockups are drawn over: the bar and four books, no count line or Add PDF. */
@Composable
internal fun LibraryBackdrop() {
    ContentColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        Modifier.fillMaxHeight(),
    ) {
        LibraryTopBar("Natural", LibraryActions())
        Box(Modifier.weight(1f)) { BookList(fakeBooks, LibraryActions(), countLine = false, bottomRoom = false) }
    }
}

/**
 * SH3-snackbars: E-TTS-01/02, E-STO-01 and E-SYS-01 stacked only to show them together; the app
 * shows one at a time, where `EventHost` places it (12 dp in, 8 dp above the navigation bar).
 */
@Composable
internal fun SnackbarsDemo() {
    Box(Modifier.fillMaxSize()) {
        // Three stacked snackbars cover most of the list at large text, which the app never does;
        // the Library itself is checked in its own goldens (LB1).
        Box(Modifier.clearAndSetSemantics {}) { LibraryBackdrop() }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2),
            verticalArrangement = Arrangement.spacedBy(Spacing.space2),
        ) {
            AppSnackbar(stringResource(R.string.error_tts_01), actionLabel = stringResource(R.string.action_details))
            // The app shows one at a time, so TalkBack never meets two "Details" together: the
            // two extra demo copies are pictures only.
            val pictureOnly = Modifier.clearAndSetSemantics {}
            AppSnackbar(stringResource(R.string.error_sto_01), pictureOnly)
            AppSnackbar(stringResource(R.string.error_sys_01), pictureOnly, stringResource(R.string.action_details))
        }
    }
}

/** One SH3 dialog as the app draws it: scrim over the Library, the card centred in the window. */
internal data class DialogDemo(
    @param:StringRes val title: Int,
    @param:StringRes val message: Int,
    @param:StringRes val confirm: Int,
    @param:StringRes val dismiss: Int? = null,
    val icon: AppIcon? = null,
)

internal val lockedDialog =
    DialogDemo(R.string.error_imp_02_title, R.string.error_imp_02, R.string.action_ok, icon = AppIcon.Lock)
internal val chooseFileDialog = DialogDemo(
    R.string.error_imp_05_title, R.string.error_imp_05, R.string.action_choose_file, R.string.action_not_now,
)
internal val noVoiceDialog = DialogDemo(
    R.string.error_tts_03_title, R.string.error_tts_03, R.string.action_open_settings, R.string.action_not_now,
)
internal val noSpaceDialog = DialogDemo(
    R.string.error_sto_02_title, R.string.error_sto_02, R.string.action_open_storage, R.string.action_not_now,
)

@Composable
internal fun DialogScreenDemo(dialog: DialogDemo) {
    Box(Modifier.fillMaxSize()) {
        // A real dialog is its own window: TalkBack cannot reach the screen behind it.
        Box(Modifier.clearAndSetSemantics {}) { LibraryBackdrop() }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim), contentAlignment = Alignment.Center) {
            DialogCard(
                title = stringResource(dialog.title),
                message = stringResource(dialog.message),
                confirmLabel = stringResource(dialog.confirm),
                onConfirm = {},
                onDismiss = {},
                modifier = Modifier.padding(horizontal = Spacing.space6),
                icon = dialog.icon,
                dismissLabel = dialog.dismiss?.let { stringResource(it) },
            )
        }
    }
}

/** SH4: a confirmation is one snackbar with no action (remove is final: no Undo). */
@Composable
internal fun ConfirmationDemo(@StringRes message: Int, megabytes: Int) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.clearAndSetSemantics {}) {
            ContentColumn(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                Modifier.fillMaxHeight(),
            ) {
                LibraryTopBar("Natural", LibraryActions())
                Box(Modifier.weight(1f)) {
                    BookList(fakeBooks.drop(1), LibraryActions(), countLine = false, bottomRoom = false)
                }
            }
        }
        AppSnackbar(
            stringResource(message, megabytes),
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2),
        )
    }
}
