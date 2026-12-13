// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import com.publicshare.readlark.segments.PinHandle
import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.index.Wav
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.Pcm
import com.publicshare.readlark.tts.api.WavWriter
import java.io.File
import java.io.InterruptedIOException

/** What a playlist item is right now (ARCHITECTURE §7). */
sealed interface Resolved {
    /** A unit's segment: wait until the store says it is Ready. */
    data class Segment(val key: SegmentKey) : Resolved

    /** Not known yet: the next part's text is still being extracted (§4.3). */
    data object Wait : Resolved

    /** A unit given up on, or a part that held nothing at the end of the book (§7 step 3a). */
    data object Silence : Resolved
}

/** Says what an item's URI stands for; asked again every time a waiting `open()` wakes. */
fun interface ItemResolver {
    fun resolve(uri: Uri): Resolved
}

/**
 * The placeholder's data source (ARCHITECTURE §7): `open()` waits until the item resolves to a
 * segment the store says is Ready (never because a file appeared, I2), checks the file is whole,
 * then reads it. While it waits, the player sits in BUFFERING with its wake lock, so it never
 * reaches ENDED early (I1).
 *
 * I13: the wait wakes every [POLL_MS] and gives up at once when the load is cancelled (Media3
 * interrupts its loader thread) or [close] is called from another thread, so a seek never waits
 * for synthesis. The segment is pinned from `open()` to `close()` (§8.4).
 */
@OptIn(UnstableApi::class)
class AwaitingSegmentDataSource(
    private val store: SegmentStore,
    private val resolver: ItemResolver,
    private val onIncomplete: () -> Unit,
) : BaseDataSource(false) {
    private var file: DataSource? = null
    private var pin: PinHandle? = null
    private var uri: Uri? = null

    @Volatile private var closed = false
    private var transferring = false // loader thread only: transferStarted was called (audit PB-20)

    override fun open(dataSpec: DataSpec): Long {
        closed = false
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val ready = await(dataSpec.uri)
        val source: DataSource = if (ready == null) ByteArrayDataSource(Silence.wav) else FileDataSource()
        val uri = if (ready == null) dataSpec.uri else Uri.fromFile(ready)
        val length = source.open(dataSpec.buildUpon().setUri(uri).build())
        file = source
        transferStarted(dataSpec)
        transferring = true
        return length
    }

    /** The file to play: a whole, Ready segment, or null for [Silence]. */
    private fun await(item: Uri): File? {
        while (true) {
            when (val what = resolver.resolve(item)) {
                Resolved.Silence -> return null
                else -> fileNow(what)?.let { return it }
            }
            if (closed || Thread.currentThread().isInterrupted) throw InterruptedIOException("load cancelled")
            try {
                Thread.sleep(POLL_MS)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("load cancelled").apply { initCause(e) }
            }
        }
    }

    /** The segment for [what] if it can play now; null to keep waiting. */
    private fun fileNow(what: Resolved): File? = when (what) {
        Resolved.Silence, Resolved.Wait -> null
        is Resolved.Segment -> {
            if (pin?.key != what.key) pinOnly(what.key)
            val state = store.state(what.key) as? SegmentState.Ready
            when {
                state == null -> null
                Wav.isComplete(state.file) -> state.file
                else -> null.also {
                    // I2: a file that is not whole is missing. Our pin goes first, so the store may delete
                    // it, then the store forgets it and the scheduler makes it again (audit PB-05).
                    pin?.close()
                    pin = null
                    store.discard(what.key)
                    onIncomplete()
                }
            }
        }
    }

    private fun pinOnly(key: SegmentKey) {
        pin?.close()
        pin = store.pin(key, PinReason.OPEN_IN_DATA_SOURCE)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val read = checkNotNull(file) { "read before open" }.read(buffer, offset, length)
        if (read != C.RESULT_END_OF_INPUT) bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        closed = true
        try {
            file?.close()
        } finally {
            file = null
            pin?.close()
            pin = null
            uri = null
            if (transferring) {
                transferring = false
                transferEnded() // the DataSource contract: every started transfer ends (audit PB-20)
            }
        }
    }

    class Factory(
        private val store: SegmentStore,
        private val resolver: ItemResolver,
        private val onIncomplete: () -> Unit,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = AwaitingSegmentDataSource(store, resolver, onIncomplete)
    }

    companion object {
        const val SCHEME = "segment"
        private const val KEY = "key"
        private const val PART = "part"

        /** I13: a waiting open notices cancellation within this, well under the 200 ms allowed. */
        const val POLL_MS = 100L

        fun uriOf(key: SegmentKey): Uri = Uri.Builder().scheme(SCHEME).authority(KEY).appendPath(key.hex).build()

        /** The first unit of [part] of the book loaded as [generation] (§4.3). */
        fun partUri(generation: Int, part: Int): Uri = Uri.Builder().scheme(SCHEME).authority(PART)
            .appendPath(generation.toString())
            .appendPath(part.toString())
            .build()

        fun keyOf(uri: Uri): SegmentKey? =
            if (uri.authority == KEY) uri.lastPathSegment?.let(::SegmentKey) else null

        /** (generation, part) of a [partUri]. */
        fun partOf(uri: Uri): Pair<Int, Int>? {
            val path = uri.pathSegments
            return if (uri.authority == PART && path.size == 2) path[0].toInt() to path[1].toInt() else null
        }
    }
}

/**
 * The audio a skipped unit plays (§7 step 3a): [Pacing.PARAGRAPH_PAUSE_MS] of silence. Held in
 * memory (about 29 KB), so there is no file to keep or clean up.
 */
object Silence {
    val wav: ByteArray by lazy {
        val samples = AudioFormat.SAMPLE_RATE * Pacing.PARAGRAPH_PAUSE_MS / MILLIS
        WavWriter.bytes(Pcm(AudioFormat.SAMPLE_RATE, 1, ShortArray(samples)))
    }

    private const val MILLIS = 1000
}
