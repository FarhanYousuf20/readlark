// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.text.PIPELINE_VERSION
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The `mediaPlayback` foreground service (ARCHITECTURE §7, F03): it owns the player, the engine
 * and the media session that the app's screens, the notification, the lock screen, headsets and
 * cars all control. Playback state lives here; screens follow it through a `MediaController` (A2).
 *
 * - Audio focus: speech content, so any loss pauses; only a transient loss resumes (ExoPlayer's
 *   focus handling, F03). Headphones or Bluetooth disconnecting pause (E-PLY-02).
 * - Nothing here calls play (I5): Media3 plays only when a controller asks, which is a user's tap.
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {
    @Inject lateinit var host: PlaybackHost

    @Inject lateinit var index: SegmentIndex

    @Inject lateinit var capabilities: CapabilityStore

    @Inject lateinit var touch: TouchYield

    // A command or load that throws is logged (area and class), never fatal (crash and ANR audit).
    private val guard = ErrorGuard.handler("playback_service") { event, area, error ->
        host.log(event, "area" to area, "error" to error)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + guard)
    private lateinit var player: ExoPlayer
    private lateinit var engine: PlaybackEngine
    private lateinit var sessionPlayer: SessionPlayer
    private lateinit var session: MediaSession

    /** The book and sentence being read: sent to the app's own controllers only (A6, no book data out). */
    private var nowExtras = Bundle()

    private fun own(controller: MediaSession.ControllerInfo) = controller.packageName == packageName

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val sources = AwaitingSegmentDataSource.Factory(index, { engine.resolve(it) }) {
            engine.requestAgain()
        }
        player = WaitingPlaylist.player(this, sources) {
            setAudioAttributes(SPEECH, true)
            setHandleAudioBecomingNoisy(true)
        }
        engine = PlaybackEngine(player, index, host, capabilities, scope, touch)
        sessionPlayer = SessionPlayer(this, player, engine, scope)
        val notifications = DefaultMediaNotificationProvider(this).apply { setSmallIcon(host.notificationIcon) }
        setMediaNotificationProvider(notifications)
        session = MediaSession.Builder(this, sessionPlayer)
            .setCallback(Callback())
            .setMediaButtonPreferences(mediaButtons(this))
            .apply { openApp(this@PlaybackService)?.let(::setSessionActivity) }
            .build()
        scope.launch {
            val watch = engine.watch.waitSeconds
            val sources = combine(engine.now, watch, engine.sleep.state, engine.heat.cooling, ::extras)
            sources.collect { extras ->
                nowExtras = extras
                session.connectedControllers.filter(::own).forEach { session.setSessionExtras(it, nowExtras) }
            }
        }
        scope.launch { host.hideTitle.collect { sessionPlayer.hideTitle = it } }
        scope.launch {
            engine.now.map { it?.docSha }.distinctUntilChanged().collect {
                sessionPlayer.cover = engine.session?.info?.title?.let { title -> host.cover(title) }
            }
        }
        scope.launch {
            engine.events.collect { event ->
                // To every controller: these carry no book data (A6), only that something happened.
                val command = SessionCommand(PlaybackCommands.eventOf(event), Bundle.EMPTY)
                session.broadcastCustomCommand(command, Bundle.EMPTY)
            }
        }
    }

    private fun extras(now: NowReading?, waitSeconds: Int?, timer: TimerNow, cooling: Boolean) = Bundle().apply {
        PlaybackCommands.putTimer(this, timer)
        if (cooling) putBoolean(PlaybackCommands.EXTRA_COOLING, true)
        if (now != null) {
            now.rCool?.let { putDouble(PlaybackCommands.EXTRA_RATE, it) }
            waitSeconds?.let { putInt(PlaybackCommands.EXTRA_WAIT_S, it) }
            putString(PlaybackCommands.EXTRA_DOC, now.docSha)
            putString(PlaybackCommands.EXTRA_VOICE, now.voice)
            putInt(PlaybackCommands.EXTRA_UNIT, now.unit)
            putInt(PlaybackCommands.EXTRA_PAGE, now.page)
            putInt(PlaybackCommands.EXTRA_CHAR, now.charStart)
            putInt(PlaybackCommands.EXTRA_MINUTES_LEFT, now.minutesLeft)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onDestroy() {
        engine.release()
        session.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    /** Media3's default player commands less [removed] (the builder is unstable API; Media3 is pinned, A1). */
    @OptIn(UnstableApi::class)
    private fun playerCommands(removed: IntArray): Player.Commands =
        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
            .apply { removed.forEach { remove(it) } }
            .build()

    private inner class Callback : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val own = own(controller)
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .apply { if (own) PlaybackCommands.own.forEach(::add) }
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailablePlayerCommands(playerCommands(if (own) NO_MEDIA_ITEMS else APP_ONLY))
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        /**
         * What SystemUI's resumption tile shows after a reboot: the book's title, or with "Hide title on
         * lock screen" (T-09) the app's name and "Listening", as the session's own metadata does.
         */
        private suspend fun resumeMetadata(docSha: String): MediaMetadata {
            val app = applicationInfo.loadLabel(packageManager).toString()
            val title = if (sessionPlayer.hideTitle) null else host.book(docSha)?.title
            return MediaMetadata.Builder()
                .setTitle(title ?: app)
                .setArtist(getString(R.string.playback_listening))
                .setAlbumTitle(app)
                .build()
        }

        /**
         * §9: system media controls can resume the last book after process death. Media3 calls this
         * only for a listener's own press (I5); the book loads at its saved sentence.
         */
        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val result = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            scope.launch {
                try {
                    val docSha = host.lastListened()
                    if (docSha == null) {
                        result.setException(UnsupportedOperationException("nothing to resume"))
                    } else {
                        val item = MediaItem.Builder().setMediaId(SessionPlayer.BOOK + docSha)
                            .setMediaMetadata(resumeMetadata(docSha)) // audit PB-23: the tile is not blank
                            .build()
                        result.set(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, 0))
                    }
                } finally {
                    // Always answered, even if reading the library threw (the scope's guard logs that).
                    if (!result.isDone) result.setException(UnsupportedOperationException("could not resume"))
                }
            }
            return result
        }

        override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
            if (own(controller)) session.setSessionExtras(controller, nowExtras)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            val result = SettableFuture.create<SessionResult>()
            scope.launch {
                // Always answered: a command that throws (a database or file error while loading, say)
                // answers ERROR_UNKNOWN and the scope's guard logs it; the app is never left waiting.
                var answer = SessionResult(SessionError.ERROR_UNKNOWN)
                try {
                    answer = run(customCommand.customAction, args)
                } finally {
                    result.set(answer)
                }
            }
            return result
        }
    }

    private suspend fun run(action: String, args: Bundle): SessionResult = when (action) {
        PlaybackCommands.LOAD -> load(args.getString(PlaybackCommands.ARG_DOC), placeIn(args))
        PlaybackCommands.SEEK_UNIT -> done { engine.seekToUnit(args.getInt(PlaybackCommands.ARG_UNIT)) }
        // A stop keeps the listener's Play, so the next book would start by itself: pause first (I5, PB-03).
        PlaybackCommands.UNLOAD -> done {
            player.pause()
            engine.unload()
        }
        PlaybackCommands.TIMER_SET -> done {
            val minutes = args.getInt(PlaybackCommands.ARG_MINUTES, 0).takeIf { it > 0 }
            engine.chapter?.let { engine.sleep.set(minutes, it) }
        }
        PlaybackCommands.TIMER_EXTEND -> done { engine.sleep.extend(args.getInt(PlaybackCommands.ARG_MINUTES)) }
        PlaybackCommands.TIMER_OFF -> done { engine.sleep.off() }
        PlaybackCommands.SWITCH_VOICE -> done { engine.switchVoice() }
        PlaybackCommands.RESTART -> done {
            player.pause() // "back to page 1, paused" (I5, PB-03)
            engine.session?.info?.docSha?.let { engine.load(it, SavedPlace(0, 0, PIPELINE_VERSION)) }
        }
        in PlaybackCommands.moves -> done { engine.navigate(PlaybackCommands.moves.getValue(action)) }
        else -> SessionResult(SessionError.ERROR_NOT_SUPPORTED)
    }

    private suspend fun done(action: suspend () -> Unit): SessionResult {
        action()
        return SessionResult(SessionResult.RESULT_SUCCESS)
    }

    private fun placeIn(args: Bundle): SavedPlace? = if (args.containsKey(PlaybackCommands.ARG_PAGE)) {
        SavedPlace(args.getInt(PlaybackCommands.ARG_PAGE), args.getInt(PlaybackCommands.ARG_CHAR), PIPELINE_VERSION)
    } else {
        null
    }

    private suspend fun load(docSha: String?, place: SavedPlace?): SessionResult = if (docSha == null) {
        SessionResult(SessionError.ERROR_BAD_VALUE)
    } else {
        val outcome = engine.load(docSha, place)
        SessionResult(SessionResult.RESULT_SUCCESS, Bundle().apply { putString(PlaybackCommands.RESULT, outcome.name) })
    }

    private companion object {
        val SPEECH: AudioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .setUsage(C.USAGE_MEDIA)
            .build()

        /** Commands that change what is loaded or how it sounds: the app's own screens only (A5 T-05). */
        val APP_ONLY = intArrayOf(
            Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_CHANGE_MEDIA_ITEMS,
            Player.COMMAND_SET_PLAYLIST_METADATA,
            Player.COMMAND_SET_SPEED_AND_PITCH,
            Player.COMMAND_SET_VOLUME,
            Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS,
            Player.COMMAND_SET_SHUFFLE_MODE,
            Player.COMMAND_SET_REPEAT_MODE,
        )

        /** Books load by LOAD only, so even the app's own controllers cannot set media items. */
        val NO_MEDIA_ITEMS = intArrayOf(Player.COMMAND_SET_MEDIA_ITEM, Player.COMMAND_CHANGE_MEDIA_ITEMS)
    }
}

/**
 * SY1 / F03: back and forward 30 s in the standard slots (the compact view works with only these
 * and play/pause); previous and next sentence as the app's own commands in the overflow slots.
 */
@OptIn(UnstableApi::class) // button slots: Media3 is pinned (A1)
private fun mediaButtons(context: Context): List<CommandButton> = listOf(
    CommandButton.Builder(CommandButton.ICON_SKIP_BACK_30)
        .setPlayerCommand(Player.COMMAND_SEEK_BACK)
        .setDisplayName(context.getString(R.string.playback_back_30))
        .setSlots(CommandButton.SLOT_BACK)
        .build(),
    CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
        .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
        .setDisplayName(context.getString(R.string.playback_forward_30))
        .setSlots(CommandButton.SLOT_FORWARD)
        .build(),
    CommandButton.Builder(CommandButton.ICON_PREVIOUS)
        .setSessionCommand(SessionCommand(PlaybackCommands.PREVIOUS_SENTENCE, Bundle.EMPTY))
        .setDisplayName(context.getString(R.string.playback_previous_sentence))
        .setSlots(CommandButton.SLOT_OVERFLOW)
        .build(),
    CommandButton.Builder(CommandButton.ICON_NEXT)
        .setSessionCommand(SessionCommand(PlaybackCommands.NEXT_SENTENCE, Bundle.EMPTY))
        .setDisplayName(context.getString(R.string.playback_next_sentence))
        .setSlots(CommandButton.SLOT_OVERFLOW)
        .build(),
)

/** Tapping the notification opens the app where it was (its task: the Reader when that was open). */
private fun openApp(context: Context): PendingIntent? {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, 0, launch, flags)
}
