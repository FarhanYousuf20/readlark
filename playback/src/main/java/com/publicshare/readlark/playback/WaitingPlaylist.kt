// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.publicshare.readlark.segments.SegmentKey

/**
 * Keeps the player's playlist at the current unit plus the next [PlaylistWindow.AHEAD], ready or
 * not (ARCHITECTURE §7). When that reaches past the loaded parts, one more item stands for the
 * first unit of the next part and waits for its text (§4.3). The window slides on every transition
 * and is rebuilt on a seek; items already queued are kept, so the player's look-ahead is never
 * thrown away. It never starts playback: only a user command may (I5). Main thread only.
 *
 * Item ids: `u:<index>` for a unit, `p:<part>` for the next part's placeholder. [onUnit] hears every
 * change of [current], and whether a user's seek caused it (the timeline needs to know, I4).
 */
@Suppress("TooManyFunctions") // the player's listener, the item resolver, and load, seek, grow and re-key
class WaitingPlaylist(
    private val player: Player,
    private val units: BookUnits,
    private val scheduler: Scheduler,
    private val generation: Int,
    private val onUnit: (unit: Int, bySeek: Boolean) -> Unit = { _, _ -> },
) : Player.Listener, ItemResolver {
    /** The unit the player is on; [BookUnits.size] while it waits for the next part. */
    var current: Int = 0
        private set

    init {
        player.addListener(this)
    }

    fun release() = player.removeListener(this)

    /** Puts the window for [unit] in the player and prepares it (no play, I5). */
    suspend fun load(unit: Int) {
        seekTo(unit)
        player.prepare()
    }

    /** A user seek to [unit] (§5.3, §7): new epoch, P0 target, window rebuilt from there. */
    suspend fun seekTo(unit: Int) {
        scheduler.seek(unit)
        current = unit
        player.setMediaItems(desired(unit).map(::item), 0, C.TIME_UNSET)
        onUnit(current, true)
    }

    /**
     * A part was appended to [units]: the placeholder may now be a unit, and the window grows. The
     * unit is reported only when that changed something: reporting the sentence being read again sent
     * the timeline back to its start and could fire the sleep timer mid-sentence (I4, audit PB-08).
     */
    fun partsAdded() {
        val before = current
        val waiting = player.currentMediaItem?.mediaId?.startsWith(PART) == true
        resolveCurrent(player.currentMediaItem)
        scheduler.advanceTo(current)
        sync()
        if (current != before || waiting) onUnit(current, false)
    }

    /** The units queued in the player now, the playing one first. */
    fun queuedUnits(): List<Int> = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        .filter { it.startsWith(UNIT) }.map { it.removePrefix(UNIT).toInt() }

    /**
     * Units were re-keyed for a new voice (§11.5): each queued item whose segment changed is replaced
     * where it stands. Items whose audio is already made keep it and play on untouched (F05-AT07).
     */
    fun rekeyed() {
        for (i in 0 until player.mediaItemCount) {
            val id = player.getMediaItemAt(i).mediaId
            if (!id.startsWith(UNIT)) continue
            val unit = id.removePrefix(UNIT).toInt()
            val queued = player.getMediaItemAt(i).localConfiguration?.uri?.let(AwaitingSegmentDataSource::keyOf)
            if (unit < units.size && queued != units[unit].key) player.replaceMediaItem(i, item(id))
        }
    }

    /**
     * True in the current sentence's last [HANDOVER_MARGIN_MS] (media time): the player may already
     * be reading the next item, and replacing it then resets the renderers, an audible gap (I7).
     */
    fun nearEnd(): Boolean {
        val duration = player.duration
        return duration != C.TIME_UNSET && duration - player.currentPosition < HANDOVER_MARGIN_MS
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return // our own rebuild
        resolveCurrent(mediaItem)
        scheduler.advanceTo(current)
        sync()
        onUnit(current, false)
    }

    private fun resolveCurrent(item: MediaItem?) {
        val id = item?.mediaId ?: return
        current = when {
            id.startsWith(UNIT) -> id.removePrefix(UNIT).toInt()
            else -> units.firstOf(id.removePrefix(PART).toInt())?.takeIf { it != BookUnits.END } ?: units.size
        }
    }

    /** Ids from [from] on: the window, then the next part's placeholder if the window reaches it. */
    private fun desired(from: Int): List<String> {
        val ids = (from..minOf(units.size - 1, from + PlaylistWindow.AHEAD)).map { "$UNIT$it" }.toMutableList()
        if (!units.complete && from + PlaylistWindow.AHEAD >= units.size) ids += "$PART${units.nextPart}"
        return ids
    }

    /** Drops what is behind, keeps queued items that still match, and appends the rest. */
    private fun sync() {
        val playing = player.currentMediaItemIndex
        if (playing > 0) player.removeMediaItems(0, playing)
        val want = desired(current).drop(1)
        val have = (1 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        val keep = have.zip(want).takeWhile { (h, w) -> h == w }.size
        if (keep < have.size) player.removeMediaItems(1 + keep, player.mediaItemCount)
        player.addMediaItems(want.drop(keep).map(::item))
    }

    private fun item(id: String): MediaItem {
        val uri = if (id.startsWith(UNIT)) {
            AwaitingSegmentDataSource.uriOf(units[id.removePrefix(UNIT).toInt()].key)
        } else {
            AwaitingSegmentDataSource.partUri(generation, id.removePrefix(PART).toInt())
        }
        return MediaItem.Builder().setMediaId(id).setUri(uri).build()
    }

    /** Called from loader threads: reads only thread-safe state. */
    override fun resolve(uri: Uri): Resolved {
        val first = AwaitingSegmentDataSource.partOf(uri)
            ?.let { (gen, part) -> if (gen == generation) units.firstOf(part) else null }
        val key: SegmentKey? = AwaitingSegmentDataSource.keyOf(uri)
            ?: first?.takeIf { it != BookUnits.END }?.let { units[it].key }
        return when {
            key != null -> if (key in scheduler.skipped) Resolved.Silence else Resolved.Segment(key)
            first == BookUnits.END -> Resolved.Silence
            else -> Resolved.Wait
        }
    }

    companion object {
        const val UNIT = "u:"
        const val PART = "p:"

        /**
         * Media3's audio sink holds at most about 0.75 s of output, up to 2.25 s of media at 3x;
         * with the decoder's own buffer, 2.5 s of media is clear of the item the renderers read next.
         */
        const val HANDOVER_MARGIN_MS = 2_500L

        /**
         * An ExoPlayer for the waiting playlist: segment URIs read through [sources], a local wake
         * lock so it keeps the CPU awake in BUFFERING (§7), and stuck-buffering detection off, since a
         * placeholder may wait as long as synthesis needs. [configure] adds the service's settings.
         */
        @OptIn(UnstableApi::class)
        fun player(
            context: Context,
            sources: DataSource.Factory,
            configure: ExoPlayer.Builder.() -> Unit = {},
        ): ExoPlayer =
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(ProgressiveMediaSource.Factory(sources))
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .setStuckBufferingDetectionTimeoutMs(Int.MAX_VALUE)
                .apply(configure)
                .build()
    }
}
