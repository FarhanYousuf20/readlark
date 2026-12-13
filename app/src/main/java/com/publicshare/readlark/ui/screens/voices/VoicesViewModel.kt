// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.models.ModelSource
import com.publicshare.readlark.navigation.VoicesModel
import com.publicshare.readlark.voice.Voice
import com.publicshare.readlark.voice.VoiceBenchmarks
import com.publicshare.readlark.voice.VoiceCatalog
import com.publicshare.readlark.voice.VoiceChoice
import com.publicshare.readlark.voice.sizeMb
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * VO1 on the real voices (F05): what is installed or possible on this phone, each voice's measured
 * tier (I8), the default marked, and the voice files' size. Choosing a voice makes it the default
 * and it takes over at the next sentence; choosing never starts playback (I5).
 */
@OptIn(ExperimentalCoroutinesApi::class) // mapLatest: a newer change replaces a slower read
@HiltViewModel
class VoicesViewModel @Inject constructor(
    private val catalog: VoiceCatalog,
    private val choice: VoiceChoice,
    private val benchmarks: VoiceBenchmarks,
    downloads: ModelSource,
    settings: SettingsStore,
) : ViewModel(), VoicesModel {
    private val refreshes = MutableStateFlow(0)

    // Rebuilt only when a download or benchmark changes kind (not on each progress tick), off the main
    // thread: the options start the phone's TTS and ask the package manager (crash and ANR audit,
    // 9 Dec 2026: on the main thread, 2 to 4 times a second, while VO1 was even in the back stack).
    override val state: StateFlow<VoicesUiState> =
        combine(
            settings.settings,
            downloads.state.map { it::class }.distinctUntilChanged(),
            benchmarks.state.map { it::class }.distinctUntilChanged(),
            refreshes,
        ) { _, _, _, _ -> }
            .mapLatest {
                val (options, selected) = catalog.options()
                val files = catalog.installedNatural().mapNotNull { catalog.entry(it)?.sizeMb() }
                VoicesUiState(options, selected, files.takeIf { it.isNotEmpty() }?.sum())
            }
            .flowOn(Dispatchers.IO)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_MS),
                VoicesUiState(emptyList(), VoiceKind.Phone),
            )

    override fun refresh() {
        refreshes.value++
    }

    private companion object {
        const val STOP_MS = 5_000L // keeps the list across a rotation, stops it soon after VO1 leaves
    }

    override fun onSelect(kind: VoiceKind) {
        viewModelScope.launch { choice.choose(Voice.of(kind)) }
    }

    /** "Paused after a problem" › Try again: the voice is back on the ladder with a clean count (§11.4). */
    override fun onTryAgain(kind: VoiceKind) {
        catalog.reset(Voice.of(kind))
        refresh()
    }

    /** Test again (VO3) for the voice marked; the natural ones show it on VO3, the phone's in place. */
    override fun onTestAgain(): VoiceKind {
        val kind = state.value.selected
        benchmarks.testAgain(Voice.of(kind).id)
        return kind
    }
}
