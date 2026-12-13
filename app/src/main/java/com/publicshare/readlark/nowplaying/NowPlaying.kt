// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.nowplaying

import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.guard
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.playback.PlaybackEvent
import android.content.Context
import com.publicshare.readlark.R
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.playback.UserCommand
import com.publicshare.readlark.ui.components.BookCover
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Singleton
import com.publicshare.readlark.ui.components.PlayButtonState
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** The loaded book as the mini player shows it (PL1). [meta] is already worded ("Page 128 · 2 h 10 min left"). */
data class NowPlaying(
    val docSha: String,
    val title: String,
    val meta: String,
    val cover: BookCover,
    val progress: Float,
    val playState: PlayButtonState,
)

/**
 * Where the UI learns which book is loaded. P4-08 implements it over the `MediaController`;
 * [playPause] is a user command, so it is the one place that may start playback (I5).
 */
interface NowPlayingSource {
    /** Null when no book is loaded: the mini player is hidden (F03 "No book"). */
    val nowPlaying: StateFlow<NowPlaying?>

    fun playPause()

    /** Stops and unloads the book (F02: removing the book that is playing); the mini player hides. */
    fun stop()
}

/**
 * The mini player's book, from the media session (P4-08d): the library row gives the title and
 * page count, the session the page, the time left and the play state. Hidden when nothing is loaded.
 */
@Singleton
class SessionNowPlaying @Inject constructor(
    private val connection: PlayerConnection,
    library: LibraryDao,
    events: AppEvents,
    @ApplicationContext context: Context,
    diagnostics: DiagnosticsLog,
) : NowPlayingSource {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + diagnostics.guard("now_playing"))

    override val nowPlaying: StateFlow<NowPlaying?> =
        combine(connection.state, library.observeLibrary()) { snapshot, rows ->
            val doc = snapshot?.let { s -> rows.firstOrNull { it.document.docSha == s.docSha }?.document }
            if (snapshot == null || doc == null) {
                null
            } else {
                val letter = doc.title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '?'
                NowPlaying(
                    docSha = doc.docSha,
                    title = doc.title,
                    meta = context.getString(
                        R.string.mini_player_meta,
                        snapshot.page + 1,
                        timeLeftText(context.resources, snapshot.minutesLeft),
                    ),
                    cover = BookCover.Letter(letter, 0),
                    progress = (snapshot.page + 1f) / maxOf(1, doc.pageCount),
                    playState = snapshot.playState,
                )
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        connection.start()
        scope.launch {
            // E-TTS-04 and E-STO-01, once per session (their codes make the snackbar host show each once too).
            connection.events.collect { event ->
                when (event) {
                    PlaybackEvent.SENTENCE_SKIPPED ->
                        events.send(AppEvent.Snackbar(R.string.error_tts_04, code = "E-TTS-04"))
                    PlaybackEvent.STORAGE_EVICTED ->
                        events.send(AppEvent.Snackbar(R.string.error_sto_01, code = "E-STO-01"))
                    PlaybackEvent.STORAGE_FULL -> events.send(
                        AppEvent.Dialog(
                            R.string.error_sto_02_title,
                            R.string.error_sto_02,
                            R.string.action_open_storage,
                            dismiss = R.string.action_not_now,
                            code = "E-STO-02",
                        ) { events.send(AppEvent.Open(Route.Storage)) },
                    )
                }
            }
        }
    }

    @UserCommand
    override fun playPause() = connection.playPause()

    override fun stop() {
        scope.launch { connection.unload() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NowPlayingModule {
    @Binds
    abstract fun nowPlayingSource(impl: SessionNowPlaying): NowPlayingSource
}
