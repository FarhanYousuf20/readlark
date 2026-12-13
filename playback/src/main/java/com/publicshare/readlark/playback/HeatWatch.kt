// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * §12 for the engine: the phone's [conditions] as the host reports them, plus, on API 28 (no
 * thermal listener), SEVERE inferred from a measured rate held below 70% of R_cool ([ThrottleGuess]).
 * [apply] gets the synthesis mode whenever it changes; [cooling] drives E-PLY-03; [holdsReady]
 * makes the resolver hold even ready audio (EMERGENCY). Main thread.
 */
class HeatWatch(
    scope: CoroutineScope,
    conditions: Flow<DeviceConditions>,
    now: () -> Long,
    /** The current voice's measured rate and R_cool, if a book is loaded and measured. */
    private val rates: () -> Pair<Double, Double?>?,
    /** Called with the new mode and the conditions behind it; may run while the engine is still being built. */
    private val apply: (Synthesis, DeviceConditions) -> Unit,
) {
    private val guess = ThrottleGuess(now)
    private var reported = DeviceConditions()
    private var inferred = false

    @Volatile var effective = DeviceConditions()
        private set

    private val _cooling = MutableStateFlow(false)
    val cooling: StateFlow<Boolean> = _cooling

    val synthesis: Synthesis get() = ThermalPolicy.synthesis(effective)

    val holdsReady: Boolean get() = ThermalPolicy.holdsReadyAudio(effective)

    init {
        scope.launch {
            conditions.collect {
                reported = it
                update()
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            scope.launch {
                while (true) {
                    delay(GUESS_EVERY_MS)
                    inferred = rates()?.let { (r, rCool) -> guess.severe(r, rCool) } ?: false
                    update()
                }
            }
        }
    }

    private fun update() {
        val heat = if (inferred) maxOf(reported.heat, Heat.SEVERE) else reported.heat
        val next = reported.copy(heat = heat)
        if (next == effective) return
        effective = next
        _cooling.value = ThermalPolicy.cooling(next)
        apply(ThermalPolicy.synthesis(next), next)
    }

    private companion object {
        /** [A] How often API 28 compares the rate with R_cool. */
        const val GUESS_EVERY_MS = 5_000L
    }
}
