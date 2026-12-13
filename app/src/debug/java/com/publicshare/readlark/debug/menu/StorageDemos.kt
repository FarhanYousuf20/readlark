// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.DialogCard
import com.publicshare.readlark.ui.screens.settings.StorageActions
import com.publicshare.readlark.ui.screens.settings.StorageScreen
import com.publicshare.readlark.ui.screens.settings.StorageUiState
import com.publicshare.readlark.ui.screens.settings.number
import com.publicshare.readlark.ui.theme.Spacing

private const val VOICE_MB = 351.0
private const val CACHE_MB = 212.0
private const val BOOKS_MB = 15.0
private const val BOOKS = 4
private const val FREE_GB = 9.4

/** ST2-storage: 578 MB in all, 9.4 GB free. */
internal val storage = StorageUiState(VOICE_MB, CACHE_MB, BOOKS_MB, BOOKS, FREE_GB)

/** ST2: nothing to clear, Clear disabled at 0 MB. */
internal val storageEmptyCache = storage.copy(cacheMb = 0.0)

/** ST2: the voice removed; its row offers Download. Small books show one decimal. */
internal val storageNoVoice = storage.copy(voiceMb = null, booksMb = 4.2, books = 1)

/** ST2: F09's Remove voice dialog over the screen. */
@Composable
internal fun RemoveVoiceDemo() {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.clearAndSetSemantics {}) { StorageScreen(storage, StorageActions()) }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim), contentAlignment = Alignment.Center) {
            DialogCard(
                title = stringResource(R.string.remove_voice_title),
                message = stringResource(R.string.remove_voice_message, number(VOICE_MB)),
                confirmLabel = stringResource(R.string.action_remove),
                onConfirm = {},
                onDismiss = {},
                modifier = Modifier.padding(horizontal = Spacing.space6),
                icon = AppIcon.Delete,
                dismissLabel = stringResource(R.string.action_cancel),
                destructive = true,
            )
        }
    }
}
