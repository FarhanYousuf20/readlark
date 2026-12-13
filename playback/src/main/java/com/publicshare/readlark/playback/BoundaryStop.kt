// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * F09 E-STO-02: "pause at the next sentence end". Armed, it pauses when the playlist next moves on
 * by itself and puts the player back at that sentence's start, so the saved place is the sentence
 * not yet heard; if the player is already waiting for audio (nothing could be written), it pauses
 * at once. It only ever pauses (I5). Main thread.
 */
class BoundaryStop(
    private val player: Player,
    private val scope: CoroutineScope,
    private val seekBack: suspend (unit: Int) -> Unit,
) {
    private var armed = false

    fun arm() {
        if (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) {
            player.pause() // no sentence is playing: stop now; the place stays at the waiting one
        } else {
            armed = player.playWhenReady
        }
    }

    /** The playlist moved on by itself to [unit]: stop before it if armed. */
    fun advanced(unit: Int) {
        if (!armed) return
        armed = false
        player.pause()
        scope.launch { seekBack(unit) }
    }

    fun disarm() {
        armed = false
    }
}
