// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Watches the player for F04: a wait while meant to play is a stall (not the one after a load or a
 * seek), counted by [StallCounter]; during a wait, [waitSeconds] is PL6's honest estimate, from
 * [expectedWaitMs], updated each second and shown only after the first second; and a new speed
 * reaches [onSpeed] (the scheduler's C, §5.1). Main thread only.
 */
class PlayerWatch(
    private val player: Player,
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val expectedWaitMs: () -> Long?,
    private val onSpeed: (Float) -> Unit,
    /** A wait for audio ended after [ms]; [afterRebuild] when it was a load's or seek's first audio. */
    private val onWaitEnded: (ms: Long, afterRebuild: Boolean) -> Unit = { _, _ -> },
) : Player.Listener {
    private val stalls = StallCounter(now)
    private var waitingSince: Long? = null
    private var afterRebuild = true
    private var ticker: Job? = null

    private val _waitSeconds = MutableStateFlow<Int?>(null)

    /** PL6 "Preparing audio, about {s} seconds"; null when not waiting or under a second. */
    val waitSeconds: StateFlow<Int?> = _waitSeconds

    private val _offer = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** F04: offer the faster voice (only a tap may switch, §11.5). */
    val offer: SharedFlow<Unit> = _offer

    init {
        player.addListener(this)
    }

    fun answered() = stalls.answered()

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // Our own rebuild (a load or a seek): its first wait is expected, not a stall.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) afterRebuild = true
    }

    /** Play pressed while already waiting (a pre-roll that started paused): the wait starts now. */
    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) =
        onPlaybackStateChanged(player.playbackState)

    override fun onPlaybackStateChanged(state: Int) {
        val waiting = state == Player.STATE_BUFFERING && player.playWhenReady
        val since = waitingSince
        if (waiting && since == null) {
            waitingSince = now()
            ticker = scope.launch { tick() }
        } else if (!waiting && since != null) {
            onWaitEnded(now() - since, afterRebuild)
            // A pause during a wait is the listener's choice, not a stall.
            if (!afterRebuild && player.playWhenReady && stalls.stalled(now() - since)) _offer.tryEmit(Unit)
            waitingSince = null
            ticker?.cancel()
            _waitSeconds.value = null
        }
        if (state == Player.STATE_READY) afterRebuild = false
    }

    private suspend fun tick() {
        // Read once, when the message first shows: the estimate is the wait from then, so the countdown
        // is the time since off it (reading it each second counted the time twice, audit PB-10).
        var expected: Long? = null
        var readAt = 0L
        while (true) {
            val since = waitingSince ?: return
            val elapsed = now() - since
            if (elapsed >= SHOW_AFTER_MS && readAt == 0L) {
                expected = expectedWaitMs()
                readAt = elapsed
            }
            val left = expected?.let { it - (elapsed - readAt) }
            val seconds = ((left ?: 0L).coerceAtLeast(0L) / MS + 1).toInt()
            _waitSeconds.value = if (elapsed < SHOW_AFTER_MS) null else seconds
            delay(MS)
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = onSpeed(playbackParameters.speed)

    fun release() {
        ticker?.cancel()
        player.removeListener(this)
    }

    private companion object {
        /** RD1 preparing: under 1 s, no message, to avoid flicker. */
        const val SHOW_AFTER_MS = 1_000L
        const val MS = 1_000L
    }
}
