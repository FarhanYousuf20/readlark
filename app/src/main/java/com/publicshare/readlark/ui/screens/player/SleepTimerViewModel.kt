// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.navigation.SleepTimerModel
import com.publicshare.readlark.nowplaying.PlayerCommand
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.playback.TimerNow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * PL4 on the real timer (F08, P4-11). The timer runs in the playback service with the loaded book;
 * this only shows it and sends the listener's choices. Choosing a preset remembers it for the sheet;
 * nothing here plays or starts a timer by itself (I5).
 */
@HiltViewModel
class SleepTimerViewModel @Inject constructor(
    private val player: PlayerConnection,
    private val settings: SettingsStore,
) : ViewModel(), SleepTimerModel {
    override val state: StateFlow<SleepTimerState> = combine(player.state, settings.settings) { s, set ->
        SleepTimerUi.state(s?.timer ?: TimerNow(), set.sleepLastPreset)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SleepTimerState.Off())

    override fun onPreset(preset: TimerPreset) {
        viewModelScope.launch { settings.update { it.copy(sleepLastPreset = SleepTimerUi.keyOf(preset)) } }
        player.send(PlayerCommand.Timer(SleepTimerUi.minutesOf(preset)))
    }

    override fun onExtend(minutes: Int) = player.send(PlayerCommand.ExtendTimer(minutes))

    override fun onTurnOff() = player.send(PlayerCommand.TimerOff)
}
