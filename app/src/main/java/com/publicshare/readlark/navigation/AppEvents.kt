// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import java.util.Locale
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The app's one queue of [AppEvent]s for the navigation host; they wait here while no activity shows. */
@Singleton
class AppEvents(private val logError: (code: String, surface: String) -> Unit) {
    /** The app's: every coded error shown goes to the private ring log as `error_shown` (F10). */
    @Inject constructor(log: DiagnosticsLog) : this({ code, surface ->
        log.log("error_shown", "code" to code.lowercase(Locale.ROOT), "surface" to surface)
    })

    /** Tests and previews: nothing is logged. */
    constructor() : this({ _, _ -> })

    private val channel = Channel<AppEvent>(Channel.BUFFERED)

    val events: Flow<AppEvent> = channel.receiveAsFlow()

    fun send(event: AppEvent) {
        when (event) {
            is AppEvent.Snackbar -> event.code?.let { logError(it, "snackbar") }
            is AppEvent.Dialog -> event.code?.let { logError(it, "dialog") }
            else -> Unit
        }
        channel.trySend(event)
    }
}
