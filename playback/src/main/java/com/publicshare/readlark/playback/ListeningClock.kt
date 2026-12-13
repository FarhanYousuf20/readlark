// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * Listening time for F10's donation card: only while audio actually plays (not paused, not waiting
 * for audio), from the monotonic [now] in ms. [playing] starts and stops it; [take] hands over the
 * whole seconds counted since the last take, keeping the rest. Main thread.
 */
class ListeningClock(private val now: () -> Long) {
    private var since: Long? = null
    private var pendingMs = 0L

    fun playing(on: Boolean) {
        val start = since
        if (on && start == null) {
            since = now()
        } else if (!on && start != null) {
            pendingMs += now() - start
            since = null
        }
    }

    /** Whole seconds listened since the last call. */
    fun take(): Long {
        since?.let { start ->
            val t = now()
            pendingMs += t - start
            since = t
        }
        val seconds = pendingMs / MS
        pendingMs -= seconds * MS
        return seconds
    }

    private companion object {
        const val MS = 1_000L
    }
}
