// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.publicshare.readlark.dev.DevOverrides
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The phone's heat and power for playback (§12): the thermal status (API 29+; API 28 has none, and
 * the engine infers throttling there), whether it is charging, and battery saver. A debug build's
 * demo menu can report a thermal status instead of the phone's (F04-AT06); release has no override.
 * Reads system broadcasts only; asks for no permission.
 */
@Singleton
class DeviceConditionsSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val overrides: DevOverrides,
) {
    val conditions: Flow<DeviceConditions> =
        combine(thermalStatus(), power(), overrides.state) { status, (charging, saver), o ->
            DeviceConditions(Heat.fromThermalStatus(o.thermalStatus ?: status), charging, saver)
        }.distinctUntilChanged()

    private fun thermalStatus(): Flow<Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return flowOf(PowerManager.THERMAL_STATUS_NONE)
        val pm = context.getSystemService(PowerManager::class.java)
        return callbackFlow {
            trySend(pm.currentThermalStatus)
            val listener = PowerManager.OnThermalStatusChangedListener { trySend(it) }
            pm.addThermalStatusListener(ContextCompat.getMainExecutor(context), listener)
            awaitClose { pm.removeThermalStatusListener(listener) }
        }
    }

    /** (charging, battery saver), from the sticky battery broadcast and the saver broadcast. */
    private fun power(): Flow<Pair<Boolean, Boolean>> = callbackFlow {
        val pm = context.getSystemService(PowerManager::class.java)
        fun send(battery: Intent?) {
            val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            trySend((plugged != 0) to pm.isPowerSaveMode)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                send(if (intent.action == Intent.ACTION_BATTERY_CHANGED) intent else latestBattery())
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        send(ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun latestBattery(): Intent? = ContextCompat.registerReceiver(
        context,
        null,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        ContextCompat.RECEIVER_NOT_EXPORTED,
    )
}
