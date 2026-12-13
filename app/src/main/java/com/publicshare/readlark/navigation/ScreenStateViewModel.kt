// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import kotlinx.coroutines.flow.StateFlow

/**
 * What each route keeps across process death (00-overview "Process death"; P2-03): the open sheet
 * and the list's scroll position, in the route's [SavedStateHandle]. One per back-stack entry.
 * Phase 3 screens keep this slot in their own ViewModels.
 */
@OptIn(SavedStateHandleSaveableApi::class)
class ScreenStateViewModel(private val handle: SavedStateHandle) : ViewModel() {
    /** [SheetRoute.encode]d; "" when no sheet is open. */
    val sheet: StateFlow<String> = handle.getStateFlow(KEY_SHEET, SheetRoute.encode(null))

    val list: LazyListState by handle.saveable(saver = LazyListState.Saver) { LazyListState() }

    fun open(sheet: SheetRoute?) {
        handle[KEY_SHEET] = SheetRoute.encode(sheet)
    }

    /** Opens [initial] the first time this entry is shown only, never again after a restore. */
    fun seed(initial: SheetRoute?) {
        if (handle.contains(KEY_SEEDED)) return
        handle[KEY_SEEDED] = true
        if (initial != null) open(initial)
    }

    private companion object {
        const val KEY_SHEET = "sheet"
        const val KEY_SEEDED = "seeded"
    }
}
