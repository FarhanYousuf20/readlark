// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A voice on the GPU gives the screen the GPU while the listener touches it (owner, 12 Dec 2026).
 * Kokoro runs on the same GPU that draws the screen; while it made a sentence a third of frames were
 * late and some took a second, so Play seemed to do nothing. A touch on the app ([touched]) stops
 * the sentence being made at once ([touches]: the scheduler cancels it, and it is made again), and no
 * sentence starts until [QUIET_MS] after the last touch ([awaitQuiet]). Voices on the CPU ignore it.
 * Thread-safe; nothing is logged.
 */
@Singleton
class TouchYield(private val now: () -> Long, private val quietMs: Long = QUIET_MS) {
    @Inject constructor() : this(SystemClock::elapsedRealtime)

    @Volatile private var last: Long? = null

    private val _touches = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Each touch, for the scheduler to stop the sentence being made. */
    val touches: SharedFlow<Unit> = _touches

    /** The listener touched the app (from the main thread). */
    fun touched() {
        last = now()
        _touches.tryEmit(Unit)
    }

    /** Suspends until [quietMs] have passed since the last touch; returns at once if there was none. */
    suspend fun awaitQuiet() {
        while (true) {
            val at = last ?: return
            val left = at + quietMs - now()
            if (left <= 0) return
            delay(left)
        }
    }

    companion object {
        /** [A, new] How long after the last touch a voice on the GPU starts the next sentence. */
        const val QUIET_MS = 2_000L

        /** No touches ever: for tests and anything without a screen. */
        val NONE = TouchYield({ 0L })
    }
}
