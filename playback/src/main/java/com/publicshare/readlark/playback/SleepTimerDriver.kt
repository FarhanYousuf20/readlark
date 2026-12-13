// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.util.Log
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The timer as the screens show it: [secondsLeft] of listening time for a duration timer. */
data class TimerNow(val mode: TimerMode = TimerMode.Off, val secondsLeft: Int = 0)

/**
 * Runs the [SleepTimer] on the player (F08, §9). At a natural sentence boundary where the timer
 * says stop, the next sentence starts and fades out over [SleepTimer.FADE_MS], then the player
 * pauses and goes back to that sentence's start, so the place saved is the next sentence and
 * resuming starts there. If the deadline passes while the player waits for audio, it pauses at
 * once. It only ever pauses (I5); after it fires the timer is off, and Play starts with no timer.
 * Lives with the session in the service, so it works with the app closed and the screen off; it
 * dies with the process, when nothing plays anyway. Main thread only.
 */
@Suppress("TooManyFunctions") // the timer's five commands, the player's two callbacks, and the fade's steps
class SleepTimerDriver(
    private val player: Player,
    private val scope: CoroutineScope,
    elapsedMs: () -> Long,
    private val seekBack: suspend (unit: Int) -> Unit,
    /** The timer ended: what it was, and whether it fired (else the listener or a new book ended it). */
    private val onEnded: (TimerMode, fired: Boolean) -> Unit = { _, _ -> },
) : Player.Listener {
    private val timer = SleepTimer(elapsedMs)
    private val _state = MutableStateFlow(TimerNow())
    val state: StateFlow<TimerNow> = _state

    private var ticker: Job? = null
    private var fade: Job? = null
    private var pausing = false
    private var firing = false

    /** Sets [minutes] of listening, or with null the end of [chapter]. */
    fun set(minutes: Int?, chapter: Int) {
        cancelFade()
        if (minutes == null) timer.startEndOfChapter(chapter) else timer.startMinutes(minutes, listening())
        if (ticker?.isActive != true) ticker = scope.launch { tick() }
        publish()
    }

    fun extend(minutes: Int) {
        timer.extend(minutes)
        publish()
    }

    fun off() {
        val was = timer.mode
        if (was != TimerMode.Off) onEnded(was, firing)
        firing = false
        cancelFade()
        timer.turnOff()
        ticker?.cancel()
        ticker = null
        publish()
    }

    /** The playlist moved on by itself to [unit], in [chapter]; null past the book's end. */
    fun advanced(unit: Int, chapter: Int?) {
        when {
            fade != null -> Unit
            chapter == null -> off() // the book ended (F03 Ended): nothing left to time
            player.playWhenReady && timer.stopsBefore(chapter) -> fadeAndStopBefore(unit)
        }
    }

    /** A seek landed in [chapter]: End of chapter follows it. */
    fun seeked(chapter: Int) {
        if (fade != null) return
        timer.seekedTo(chapter)
        publish()
    }

    private fun fadeAndStopBefore(unit: Int) {
        fade = scope.launch {
            Log.i(LOG_TAG, "fade") // timing only, no book data (UF9 checks the fade from these lines)
            repeat(FADE_STEPS) { step ->
                player.volume = 1f - (step + 1).toFloat() / FADE_STEPS
                delay(SleepTimer.FADE_MS / FADE_STEPS)
            }
            pause()
            Log.i(LOG_TAG, "paused")
            seekBack(unit)
            player.volume = 1f
            fade = null
            firing = true
            off()
        }
    }

    private fun cancelFade() {
        fade?.cancel()
        fade = null
        player.volume = 1f
    }

    private fun pause() {
        pausing = true
        player.pause()
        pausing = false
    }

    private suspend fun tick() {
        while (true) { // cancelled with the timer (off), at its delay
            delay(TICK_MS)
            val waiting = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
            if (fade == null && waiting && timer.dueWhileWaiting()) {
                pause() // no sentence plays: stop at once; the place stays at the waiting sentence
                Log.i(LOG_TAG, "paused while waiting")
                firing = true
                off()
            }
            publish()
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        timer.listening(listening())
        // The listener paused or played during the fade: they are in charge now; the timer is done.
        if (fade != null && !pausing) off()
        publish()
    }

    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        timer.listening(listening()) // a call holds playback: the timer waits with it
        publish()
    }

    private fun listening() =
        player.playWhenReady && player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE

    private fun publish() {
        _state.value = TimerNow(timer.mode, ((timer.remainingMs + MS_PER_S - 1) / MS_PER_S).toInt())
    }

    private companion object {
        const val FADE_STEPS = 20
        const val LOG_TAG = "SleepTimer"
        const val TICK_MS = 1_000L
        const val MS_PER_S = 1_000L
    }
}
