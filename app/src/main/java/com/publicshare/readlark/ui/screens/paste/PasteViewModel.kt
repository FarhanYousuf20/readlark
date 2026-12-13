// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.paste

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.importing.PasteDraft
import com.publicshare.readlark.importing.PasteOutcome
import com.publicshare.readlark.importing.PasteSaver
import com.publicshare.readlark.navigation.PasteModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * LB3 Paste text (F01). The title and text survive rotation (this ViewModel) and process death
 * (its SavedStateHandle) up to [SAVED_TEXT_MAX] characters; a longer draft is too big for Android's
 * saved state and is lost on process death only. Shared text arrives through [PasteDraft].
 */
@HiltViewModel
class PasteViewModel @Inject constructor(
    private val handle: SavedStateHandle,
    private val saver: PasteSaver,
    draft: PasteDraft,
) : ViewModel(), PasteModel {
    private val _state = MutableStateFlow(
        PasteUiState(
            title = handle[KEY_TITLE] ?: "",
            text = draft.take() ?: handle[KEY_TEXT] ?: "",
        ),
    )
    override val state: StateFlow<PasteUiState> = _state

    private val _done = Channel<PasteOutcome>(Channel.BUFFERED)

    /** What happened to Save: the screen opens the book or tells the user. */
    override val done: Flow<PasteOutcome> = _done.receiveAsFlow()

    init {
        persist(_state.value)
    }

    override fun onTitle(title: String) = edit { it.copy(title = title) }

    override fun onText(text: String) = edit { it.copy(text = text) }

    override fun onSave() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            // A save that fails (a disk error) leaves the text on screen to save again (audit UI-16).
            val outcome = try {
                runCatching { saver.save(current.text, current.title) }.getOrNull()
            } finally {
                _state.update { it.copy(saving = false) }
            }
            outcome?.let { _done.send(it) }
        }
    }

    /** Back: leaves at once with nothing typed, else asks first (F01 "Discard this text?"). */
    override fun onBack(): Boolean {
        if (_state.value.text.isBlank()) return true
        _state.update { it.copy(confirmDiscard = true) }
        return false
    }

    override fun onKeepEditing() = _state.update { it.copy(confirmDiscard = false) }

    private fun edit(change: (PasteUiState) -> PasteUiState) {
        _state.update(change)
        persist(_state.value)
    }

    private fun persist(state: PasteUiState) {
        handle[KEY_TITLE] = state.title
        handle[KEY_TEXT] = state.text.takeIf { it.length <= SAVED_TEXT_MAX }
    }

    companion object {
        private const val KEY_TITLE = "title"
        private const val KEY_TEXT = "text"

        /** [A, new] Saved state goes through a ~1 MB Binder limit; 100k characters is about 200 KB. */
        const val SAVED_TEXT_MAX = 100_000
    }
}
