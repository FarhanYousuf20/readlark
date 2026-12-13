// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import com.publicshare.readlark.voice.VoiceRemoval
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.R
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.StorageModel
import com.publicshare.readlark.playback.DocumentAudio
import com.publicshare.readlark.playback.ErrorGuard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * ST2 on real data (F09, P4-13b): the listening cache from the segment index, the books' copies
 * and how many, and the phone's free space. The natural voice arrives with Phase 5; until then it
 * shows as not installed, with Download. Clear removes every unpinned segment (I3): the playing
 * book's next 90 s stay. Sizes only, never a title or a path.
 */
@HiltViewModel
class StorageViewModel @Inject constructor(
    private val audio: DocumentAudio,
    private val storage: AppStorage,
    private val library: LibraryDao,
    private val events: AppEvents,
    private val log: DiagnosticsLog,
    private val removal: VoiceRemoval,
) : ViewModel(), StorageModel {
    private val _state =
        MutableStateFlow(StorageUiState(voiceMb = null, cacheMb = 0.0, booksMb = 0.0, books = 0, freeGb = 0.0))
    override val state: StateFlow<StorageUiState> = _state

    init {
        viewModelScope.launch { refresh() }
    }

    override fun onClearCache() {
        if (_state.value.clearing) return
        _state.update { it.copy(clearing = true) }
        viewModelScope.launch {
            // A clear that fails part way is logged by class, not a crash; Clear works again (UI-16).
            try {
                val freed = audio.clear()
                log.log("cache_evict", "freed_mb" to freed / BYTES_PER_MB, "reason" to "user")
                events.send(AppEvent.Snackbar(R.string.cache_cleared, args = listOf((freed / BYTES_PER_MB).toInt())))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
                log.log(ErrorGuard.EVENT, "area" to "clear_cache", "error" to ErrorGuard.name(e))
            } finally {
                runCatching { refresh() }
                _state.update { it.copy(clearing = false) }
            }
        }
    }

    private suspend fun refresh() {
        val cache = audio.totalBytes()
        val (books, free) = withContext(Dispatchers.IO) { folderBytes(storage.libraryDir) to storage.freeBytes() }
        val count = library.observeLibrary().first().size
        // Voice sizes as VO1 and the store give them, in decimal MB (P5-02).
        val voice = withContext(Dispatchers.IO) { removal.catalog.installedBytes() }
        _state.update {
            it.copy(
                voiceMb = voice.takeIf { b -> b > 0 }?.let { b -> b / VOICE_MB },
                cacheMb = cache / MB,
                booksMb = books / MB,
                books = count,
                freeGb = free / GB,
            )
        }
    }

    /**
     * F09 Remove voice: the dialog first ("This frees {n} MB"), then F05 Remove (F05-AT09): a book
     * reading with the voice goes on in the next one from the next sentence.
     */
    override fun onRemoveVoice() {
        val mb = _state.value.voiceMb ?: return
        events.send(
            AppEvent.Dialog(
                title = R.string.remove_voice_title,
                message = R.string.remove_voice_message,
                confirm = R.string.action_remove,
                dismiss = R.string.action_cancel,
                messageArgs = listOf(number(mb)),
            ) {
                viewModelScope.launch {
                    removal.removeNatural()
                    refresh()
                }
            },
        )
    }

    private fun folderBytes(dir: File): Long = dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L

    private companion object {
        const val BYTES_PER_MB = 1_048_576L
        const val MB = 1_048_576.0
        const val GB = 1_073_741_824.0
        const val VOICE_MB = 1_000_000.0
    }
}
