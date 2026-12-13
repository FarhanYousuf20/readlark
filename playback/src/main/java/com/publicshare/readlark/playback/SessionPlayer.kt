// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What every media surface sees (ARCHITECTURE §9, F03, SY1 to SY3): the private per-sentence
 * playlist becomes one item per chapter, with the position and duration in 1x content time from
 * [ChapterTimeline]. Back/forward and headset previous/next skip 30 s of listening and snap to the
 * start of the sentence they land in; scrubbing does the same. Title is the book, artist the
 * chapter ("Pages 1–10"), unless "Hide title on lock screen" is on: then the app's name and
 * "Listening", with no cover. Chapter jumps by button are not offered in v1.
 *
 * Play and pause pass through untouched: Media3 calls them only for a listener's command (I5).
 */
@OptIn(UnstableApi::class)
class SessionPlayer(
    private val context: Context,
    private val exo: Player,
    private val engine: PlaybackEngine,
    private val scope: CoroutineScope,
) : ForwardingSimpleBasePlayer(exo) {
    private val appName = context.applicationInfo.loadLabel(context.packageManager).toString()

    /** F03: book title hidden from every media surface. */
    var hideTitle: Boolean = false
        set(value) {
            field = value
            invalidateState()
        }

    /** The letter cover of the loaded book (SY1); null until made. */
    var cover: ByteArray? = null
        set(value) {
            field = value
            invalidateState()
        }

    init {
        check(exo.applicationLooper == Looper.getMainLooper()) { "the session player runs on the main thread" }
        engine.onTimelineChanged = { invalidateState() }
    }

    override fun getState(): State {
        val base = super.getState()
        val book = engine.session ?: return base
        val timeline = book.timeline
        val preparing = base.playbackState == Player.STATE_BUFFERING && base.playWhenReady
        val chapters = (0 until timeline.chapterCount).map { chapter ->
            val current = chapter == timeline.chapter
            val duration = if (current) timeline.durationUs() else timeline.chapterDurationUs(chapter)
            MediaItemData.Builder("chapter-$chapter")
                .setMediaItem(
                    MediaItem.Builder()
                        .setMediaId("$BOOK${book.info.docSha}#$chapter")
                        .setMediaMetadata(metadata(book, chapter, preparing && chapter == timeline.chapter))
                        .build(),
                )
                .setDurationUs(duration ?: C.TIME_UNSET)
                .setIsSeekable(true)
                .build()
        }
        val position = PositionSupplier { timeline.positionUs(exo.currentPosition * US_PER_MS) / US_PER_MS }
        return base.buildUpon()
            .setPlaylist(chapters)
            .setCurrentMediaItemIndex(timeline.chapter.coerceIn(0, chapters.size - 1))
            .setContentPositionMs(position)
            .setContentBufferedPositionMs(position)
            .setTotalBufferedDurationMs(PositionSupplier.ZERO)
            .setSeekBackIncrementMs(SKIP_MS)
            .setSeekForwardIncrementMs(SKIP_MS)
            .setAvailableCommands(commands(base.availableCommands))
            .build()
    }

    private fun metadata(book: BookSession, chapter: Int, preparing: Boolean): MediaMetadata {
        val pages = BookUnits.pagesOf(chapter, book.info.pageCount)
        val builder = MediaMetadata.Builder().setAlbumTitle(appName)
        return if (hideTitle) {
            builder.setTitle(appName).setArtist(context.getString(R.string.playback_listening)).build()
        } else {
            val artist = if (preparing) {
                context.getString(R.string.playback_preparing)
            } else {
                context.getString(R.string.playback_chapter_pages, pages.first, pages.last)
            }
            builder.setTitle(book.info.title)
                .setArtist(artist)
                .apply { cover?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
                .build()
        }
    }

    /** Skips and scrubbing on; chapter jumps off (v1); set-items stays for media resumption only. */
    private fun commands(from: Player.Commands): Player.Commands = from.buildUpon()
        .addAll(
            COMMAND_SEEK_BACK, COMMAND_SEEK_FORWARD, COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_NEXT,
            COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, COMMAND_SEEK_TO_DEFAULT_POSITION, COMMAND_SET_MEDIA_ITEM,
        )
        .removeAll(COMMAND_SEEK_TO_MEDIA_ITEM, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        .build()

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val book = engine.session ?: return Futures.immediateVoidFuture()
        val timeline = book.timeline
        val nowUs = timeline.positionUs(exo.currentPosition * US_PER_MS)
        // F03: 30 s of listening at the current speed.
        val skipUs = (SKIP_MS * US_PER_MS * exo.playbackParameters.speed).toLong()
        val target = when (seekCommand) {
            COMMAND_SEEK_BACK, COMMAND_SEEK_TO_PREVIOUS -> timeline.unitAt(timeline.chapter, nowUs - skipUs)
            COMMAND_SEEK_FORWARD, COMMAND_SEEK_TO_NEXT -> timeline.unitAt(timeline.chapter, nowUs + skipUs)
            COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM -> timeline.unitAt(timeline.chapter, positionMs * US_PER_MS)
            COMMAND_SEEK_TO_DEFAULT_POSITION -> timeline.unitAt(timeline.chapter, 0)
            else -> null
        }
        val control = when (seekCommand) {
            COMMAND_SEEK_BACK, COMMAND_SEEK_TO_PREVIOUS -> ControlTrace.Control.BACK
            else -> ControlTrace.Control.FORWARD
        }
        return if (target == null) {
            Futures.immediateVoidFuture()
        } else {
            run {
                engine.seekToUnit(target)
                ControlTrace.end(control) // F03-AT02: the playlist is on the target sentence
            }
        }
    }

    /** F03-AT02: play or pause is applied here; the trace section the UI opened closes. */
    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> =
        super.handleSetPlayWhenReady(playWhenReady).also {
            ControlTrace.end(if (playWhenReady) ControlTrace.Control.PLAY else ControlTrace.Control.PAUSE)
        }

    /** Only media resumption sets items (controllers cannot, A5 T-05): "book:<docSha>" loads that book. */
    override fun handleSetMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<*> {
        val docSha = mediaItems.singleOrNull()?.mediaId?.removePrefix(BOOK)?.substringBefore('#')
        return if (docSha.isNullOrEmpty()) Futures.immediateVoidFuture() else run { engine.load(docSha) }
    }

    private fun run(action: suspend () -> Unit): ListenableFuture<*> {
        val done = SettableFuture.create<Unit>()
        scope.launch {
            // Always answered, even if the action throws (the scope's guard logs it): Media3 waits on it.
            try {
                action()
            } finally {
                done.set(Unit)
            }
        }
        return done
    }

    companion object {
        /** F03: back and forward 30 s; headset and car previous/next too. */
        const val SKIP_MS = 30_000L

        /** Media id prefix of a whole book (media resumption, §9). */
        const val BOOK = "book:"

        private const val US_PER_MS = 1_000L
    }
}
