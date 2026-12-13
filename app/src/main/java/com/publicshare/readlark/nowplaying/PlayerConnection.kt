// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.nowplaying

import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.guard
import com.publicshare.readlark.playback.ControlTrace
import com.publicshare.readlark.playback.PlaybackEvent
import com.publicshare.readlark.playback.TimerMode
import com.publicshare.readlark.playback.TimerNow
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.publicshare.readlark.playback.LoadResult
import com.publicshare.readlark.playback.Move
import com.publicshare.readlark.playback.PlaybackCommands
import com.publicshare.readlark.playback.PlaybackService
import com.publicshare.readlark.playback.SavedPlace
import com.publicshare.readlark.playback.UserCommand
import com.publicshare.readlark.ui.components.PlayButtonState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The loaded book as the app's screens show it, from the media session (A2). */
data class PlayerSnapshot(
    val docSha: String,
    val unit: Int,
    val page: Int,
    /** Where the sentence starts in its page's text (F07: the Reader's highlight). */
    val charStart: Int,
    val minutesLeft: Int,
    val playState: PlayButtonState,
    val chapter: Int,
    val positionMs: Long,
    val durationMs: Long,
    val speed: Float,
    /** The voice's measured R_cool (§11.3); null until measured. */
    val rate: Double? = null,
    /** PL6: seconds of waiting left; null when not waiting. */
    val waitSeconds: Int? = null,
    /** F08: the sleep timer; [TimerMode.Off] when none runs. */
    val timer: TimerNow = TimerNow(),
    /** E-PLY-03: too hot, synthesis stopped (§12); a wait now is "Cooling down…". */
    val cooling: Boolean = false,
    /** The engine reading the book (`kokoro-gpu`, `system:<package>`…); empty until known. */
    val voice: String = "",
)

/**
 * The app's one MediaController (A2: screens talk to playback only through the media session).
 * Connecting never plays (I5); [play] and [loadAndPlay] are the only starts, and only a listener's
 * tap calls them. The snapshot refreshes on every player event, and twice a second while playing
 * for the scrubber.
 */
@Singleton
@Suppress("TooManyFunctions") // one per kind of command the app sends, as the session defines them
class PlayerConnection @Inject constructor(
    @ApplicationContext private val context: Context,
    diagnostics: DiagnosticsLog,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + diagnostics.guard("player"))
    // Main thread only. A failed connection is not kept: the next command connects again, instead of
    // every later command rethrowing the first failure (crash and ANR audit, 9 Dec 2026).
    private var connection: Deferred<MediaController>? = null

    private fun connection(): Deferred<MediaController> =
        connection?.takeUnless { it.isCompleted && it.getCompletionExceptionOrNull() != null }
            ?: scope.async { connect() }.also { connection = it }

    private val _state = MutableStateFlow<PlayerSnapshot?>(null)

    /** Null when no book is loaded (F03 "No book": the mini player hides). */
    val state: StateFlow<PlayerSnapshot?> = _state

    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = EVENT_BUFFER)

    /** E-TTS-04 (a sentence skipped), E-STO-01 and E-STO-02 (storage), as the service reports them. */
    val events: SharedFlow<PlaybackEvent> = _events

    private val _switchingTo = MutableStateFlow<String?>(null)
    private var switchToken = 0 // main thread only

    /**
     * The voice ([com.publicshare.readlark.voice.Voice] id) the listener just chose while it is not
     * reading yet: starting a natural voice takes seconds, so the screens show the choice at once
     * instead of the old voice (owner, 9 Dec 2026: "it not selecting the voice"). Null otherwise.
     */
    val switchingTo: StateFlow<String?> = _switchingTo

    /** The listener chose [voiceId] for the loaded book: it takes over at the next sentence (F05). */
    fun switchVoice(voiceId: String) {
        val token = ++switchToken
        _switchingTo.value = voiceId
        scope.launch {
            try {
                custom(controller(), PlaybackCommands.SWITCH_VOICE)
            } finally {
                if (token == switchToken) _switchingTo.value = null // a newer choice keeps its own
            }
        }
    }

    /** Connects (once); safe to call from every screen. */
    fun start() {
        connection().start()
    }

    private suspend fun controller(): MediaController = connection().await()

    private suspend fun connect(): MediaController {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val listener = object : MediaController.Listener {
            override fun onCustomCommand(controller: MediaController, command: SessionCommand, args: Bundle):
                ListenableFuture<SessionResult> {
                PlaybackEvent.entries.firstOrNull { PlaybackCommands.eventOf(it) == command.customAction }
                    ?.let(_events::tryEmit)
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }

            override fun onExtrasChanged(controller: MediaController, extras: Bundle) = refresh(controller)

            // Audit PB-06: Android stopped the idle service. The next command connects again, instead of
            // every tap going to a controller that no longer reaches it.
            override fun onDisconnected(controller: MediaController) = disconnected(controller)
        }
        val controller = MediaController.Builder(context, token).setListener(listener).buildAsync().await()
        controller.addListener(
            object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    refresh(controller)
                    tickWhilePlaying(controller)
                }
            },
        )
        refresh(controller)
        tickWhilePlaying(controller)
        connected = controller
        return controller
    }

    private var connected: MediaController? = null // main thread only: the live controller
    private var ticker: Job? = null // main thread only

    /** The scrubber moves twice a second while audio plays; nothing wakes while paused (audit PB-06). */
    private fun tickWhilePlaying(c: MediaController) {
        if (!c.isPlaying) {
            ticker?.cancel()
            ticker = null
        } else if (ticker?.isActive != true) {
            ticker = scope.launch {
                while (true) {
                    delay(TICK_MS)
                    refresh(c)
                }
            }
        }
    }

    private fun disconnected(c: MediaController) {
        ticker?.cancel()
        ticker = null
        if (connected === c) {
            connected = null
            connection = null
        }
        c.release()
        startShowing(null)
        _state.value = null // no book is loaded in a service that has stopped
    }

    private val _starting = MutableStateFlow<String?>(null)
    private var playSent = false // main thread only: the start's play() has reached the controller
    private var startToken = 0 // main thread only: a Pause during a load cancels that load's play

    /**
     * The book whose Play was just pressed, from the tap until its audio starts, it pauses or the
     * start fails: the button shows Preparing at once, even while the book and its voice load
     * (owner, 12 Dec 2026: "I press play then it should show loading icon"). Null otherwise.
     */
    val starting: StateFlow<String?> = _starting

    private fun startShowing(docSha: String?): Int {
        playSent = false
        _starting.value = docSha
        return ++startToken
    }

    private fun refresh(c: MediaController) {
        val over = c.isPlaying || c.playbackState == Player.STATE_ENDED || c.playerError != null
        val refused = playSent && !c.playWhenReady // paused elsewhere, or the session did not play
        if (_starting.value != null && (over || refused)) startShowing(null)
        val snapshot = snapshotOf(c)
        _state.value = if (snapshot != null && snapshot.docSha == _starting.value && !c.isPlaying) {
            snapshot.copy(playState = PlayButtonState.Preparing)
        } else {
            snapshot
        }
    }

    /** Loads [docSha] paused: at [place] if given (F07), else at its saved sentence (F03). */
    suspend fun load(docSha: String, place: SavedPlace? = null): LoadResult {
        val (command, args) = PlaybackCommands.load(docSha, place)
        val result = controller().sendCustomCommand(command, args).await()
        return result.extras.getString(PlaybackCommands.RESULT)?.let(LoadResult::valueOf) ?: LoadResult.MISSING
    }

    /**
     * The Reader opened [docSha]: load it paused, unless another book is playing (SY4: that one keeps
     * playing, and this one loads when the listener presses Play).
     */
    suspend fun prepare(docSha: String) {
        val c = controller()
        refresh(c)
        val other = _state.value?.takeIf { it.docSha != docSha }
        if (other == null || !c.playWhenReady) load(docSha)
    }

    /** The listener pressed Play on [docSha]: load it if another book is loaded, then play. */
    @UserCommand
    suspend fun loadAndPlay(docSha: String, place: SavedPlace? = null): LoadResult {
        val token = startShowing(docSha)
        var result = LoadResult.MISSING
        try {
            result = if (_state.value?.docSha == docSha && place == null) LoadResult.LOADED else load(docSha, place)
            // Paused while it loaded: the listener's later tap wins, so nothing plays (I5)
            if (result == LoadResult.LOADED && token == startToken) played(controller())
        } finally {
            if (result != LoadResult.LOADED && token == startToken) startShowing(null) // no voice, missing, failed
        }
        return result
    }

    /** Sends play for a start shown as Preparing; only [loadAndPlay] and [playPause], the listener's taps, call it. */
    @UserCommand
    private fun played(c: MediaController) {
        c.play()
        playSent = true
        refresh(c)
    }

    /** The F03-AT02 trace section [command] opens, if it is one of the timed controls. */
    private fun traced(command: PlayerCommand): ControlTrace.Control? = when (command) {
        PlayerCommand.Pause -> ControlTrace.Control.PAUSE
        PlayerCommand.Back30 -> ControlTrace.Control.BACK
        PlayerCommand.Forward30 -> ControlTrace.Control.FORWARD
        else -> null
    }

    /** The listener pressed Play or Pause on the loaded book. */
    @UserCommand
    fun playPause() {
        scope.launch {
            val c = controller()
            if (c.playWhenReady) {
                ControlTrace.begin(ControlTrace.Control.PAUSE)
                startShowing(null)
                c.pause()
            } else {
                ControlTrace.begin(ControlTrace.Control.PLAY)
                startShowing(_state.value?.docSha)
                played(c)
            }
        }
    }

    /** Every other command: none of them starts playback (I5). */
    fun send(command: PlayerCommand) {
        scope.launch {
            val c = controller()
            traced(command)?.let(ControlTrace::begin) // F03-AT02: closed where the player applies it
            when (command) {
                PlayerCommand.Pause -> {
                    startShowing(null)
                    c.pause()
                }
                PlayerCommand.Back30 -> c.seekBack()
                PlayerCommand.Forward30 -> c.seekForward()
                is PlayerCommand.SeekTo -> c.seekTo((c.duration.coerceAtLeast(0) * command.fraction).toLong())
                is PlayerCommand.Speed -> c.setPlaybackSpeed(command.speed)
                is PlayerCommand.Navigate ->
                    custom(c, PlaybackCommands.moves.entries.first { it.value == command.move }.key)
                is PlayerCommand.SeekUnit -> PlaybackCommands.seekUnit(command.unit).let { (cmd, args) ->
                    c.sendCustomCommand(cmd, args).await()
                }
                PlayerCommand.Restart -> custom(c, PlaybackCommands.RESTART)
                is PlayerCommand.Timer -> c.sendCustomCommand(PlaybackCommands.timer(command.minutes)).await()
                is PlayerCommand.ExtendTimer ->
                    c.sendCustomCommand(PlaybackCommands.extendTimer(command.minutes)).await()
                PlayerCommand.TimerOff -> c.sendCustomCommand(PlaybackCommands.timerOff()).await()
            }
        }
    }

    /** The default voice takes over at the next sentence; returns once it reads (F09 Remove voice: then delete). */
    suspend fun switchVoice() = custom(controller(), PlaybackCommands.SWITCH_VOICE)

    /** Stops and unloads the book (F02: removing the book that is playing). */
    suspend fun unload() = custom(controller(), PlaybackCommands.UNLOAD)

    private companion object {
        const val TICK_MS = 500L
        const val EVENT_BUFFER = 4
    }
}

/** Commands from the app's screens that never start playback (I5). */
sealed interface PlayerCommand {
    data object Pause : PlayerCommand

    data object Back30 : PlayerCommand

    data object Forward30 : PlayerCommand

    /** The scrubber, as a share of the chapter: snaps to a sentence start (§9). */
    data class SeekTo(val fraction: Float) : PlayerCommand

    data class Navigate(val move: Move) : PlayerCommand

    data class SeekUnit(val unit: Int) : PlayerCommand

    /** F03 Ended, confirmed: page 1, paused. */
    data object Restart : PlayerCommand

    /** F04: heard within 0.5 s (a player speed change only in v1's single band, §6.2). */
    data class Speed(val speed: Float) : PlayerCommand

    /** F08: [minutes] of listening, or with null the end of the current chapter. Never plays. */
    data class Timer(val minutes: Int?) : PlayerCommand

    /** F08 +5 / +15 min. */
    data class ExtendTimer(val minutes: Int) : PlayerCommand

    data object TimerOff : PlayerCommand

    /** The chosen voice (the default voice setting) takes over at the next sentence (F05, F11 Switch). */
}

private suspend fun MediaController.sendCustomCommand(pair: Pair<SessionCommand, Bundle>) =
    sendCustomCommand(pair.first, pair.second)

private suspend fun custom(c: MediaController, action: String) {
    c.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), Bundle.EMPTY).await()
}

/** The loaded book from the session extras (own controllers only) and the player's state; null if none. */
private fun snapshotOf(c: MediaController): PlayerSnapshot? {
    val extras = c.sessionExtras
    val docSha = extras.getString(PlaybackCommands.EXTRA_DOC) ?: return null
    return PlayerSnapshot(
        docSha = docSha,
        unit = extras.getInt(PlaybackCommands.EXTRA_UNIT),
        page = extras.getInt(PlaybackCommands.EXTRA_PAGE),
        charStart = extras.getInt(PlaybackCommands.EXTRA_CHAR),
        minutesLeft = extras.getInt(PlaybackCommands.EXTRA_MINUTES_LEFT),
        playState = playState(c),
        chapter = c.currentMediaItemIndex,
        positionMs = c.currentPosition,
        durationMs = c.duration.coerceAtLeast(0),
        speed = c.playbackParameters.speed,
        rate = if (extras.containsKey(PlaybackCommands.EXTRA_RATE)) {
            extras.getDouble(PlaybackCommands.EXTRA_RATE)
        } else {
            null
        },
        waitSeconds = if (extras.containsKey(PlaybackCommands.EXTRA_WAIT_S)) {
            extras.getInt(PlaybackCommands.EXTRA_WAIT_S)
        } else {
            null
        },
        timer = timerOf(extras),
        cooling = extras.getBoolean(PlaybackCommands.EXTRA_COOLING),
        voice = extras.getString(PlaybackCommands.EXTRA_VOICE).orEmpty(),
    )
}

/** F08: the timer from the session extras (PlaybackCommands.putTimer). */
private fun timerOf(extras: Bundle): TimerNow {
    if (!extras.containsKey(PlaybackCommands.EXTRA_TIMER_MINUTES)) return TimerNow()
    val minutes = extras.getInt(PlaybackCommands.EXTRA_TIMER_MINUTES)
    return if (minutes == PlaybackCommands.TIMER_CHAPTER) {
        TimerNow(TimerMode.EndOfChapter(extras.getInt(PlaybackCommands.EXTRA_TIMER_CHAPTER)))
    } else {
        TimerNow(TimerMode.Duration(minutes), extras.getInt(PlaybackCommands.EXTRA_TIMER_LEFT_S))
    }
}

private fun playState(c: MediaController): PlayButtonState = when {
    c.playbackState == Player.STATE_ENDED -> PlayButtonState.Replay
    c.playWhenReady && c.playbackState == Player.STATE_BUFFERING -> PlayButtonState.Preparing
    c.playWhenReady -> PlayButtonState.Pause
    else -> PlayButtonState.Play
}

/** Waits for a Guava future without blocking a thread. */
suspend fun <T> ListenableFuture<T>.await(): T = suspendCancellableCoroutine { cont ->
    addListener(
        {
            try {
                cont.resume(Futures.getDone(this))
            } catch (e: java.util.concurrent.ExecutionException) {
                cont.resumeWithException(e.cause ?: e)
            } catch (e: java.util.concurrent.CancellationException) {
                // Audit PB-06: a command cancelled by a disconnect ends its caller instead of hanging it.
                cont.cancel(e)
            }
        },
        MoreExecutors.directExecutor(),
    )
    cont.invokeOnCancellation { cancel(false) }
}
