// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.testing.FakeSegmentStore
import com.publicshare.readlark.testing.FakeSynthesizer
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Collections

/**
 * The waiting playlist against a real ExoPlayer (ARCHITECTURE §7).
 * - I1 / U14: with the voice slower than playback, the player waits in BUFFERING between units and
 *   reaches STATE_ENDED only after the document's last unit.
 * - I13: a seek frees a load that is waiting for a segment within 200 ms, and the new unit's load
 *   starts within 200 ms.
 * The test stands in for the user's Play (I5). The player's volume is 0, so nothing is heard.
 */
@RunWith(AndroidJUnit4::class)
class WaitingPlaylistDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "waiting-test").apply {
        deleteRecursively()
        mkdirs()
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var player: ExoPlayer? = null

    @After fun tearDown() {
        runBlocking { withContext(Dispatchers.Main) { player?.release() } }
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun units(count: Int) = List(count) {
        SpeechUnit(it, "Unit $it says a few words.", emptyList(), 0, PauseAfter.SENTENCE, 20)
    }

    @Test fun aSlowVoiceWaitsBetweenUnitsAndNeverEndsEarly() = runBlocking {
        val count = 14
        val synth = FakeSynthesizer(realTimeFactor = 0.6, audible = true)
        val store = FakeSegmentStore(dir)
        val units = PlayUnits.of("doc", units(count), synth)
        val book = units.asBook()
        val scheduler = Scheduler("doc", book, store, synth, scope, now = SystemClock::elapsedRealtime)
            .also { it.start() }
        val events = Collections.synchronizedList(mutableListOf<String>())
        val done = CompletableDeferred<Unit>()
        lateinit var playlist: WaitingPlaylist
        withContext(Dispatchers.Main) {
            val p = WaitingPlaylist.player(context, sources(store) { playlist }).also { player = it }
            playlist = WaitingPlaylist(p, book, scheduler, 1)
            p.addListener(
                object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        events += "state $state at ${playlist.current}"
                        if (state == Player.STATE_ENDED) done.complete(Unit)
                    }

                    override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                        events += "unit ${item?.mediaId}"
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        events += "error ${error.errorCodeName}"
                        done.complete(Unit)
                    }
                },
            )
            p.volume = 0f
            playlist.load(0)
            p.playWhenReady = true
        }
        withTimeout(TIMEOUT_MS) { done.await() }
        val log = events.toList()
        assertTrue("no player error: $log", log.none { it.startsWith("error") })
        val ends = log.filter { it.startsWith("state ${Player.STATE_ENDED}") }
        assertEquals("ENDED only at the last unit: $log", listOf("state ${Player.STATE_ENDED} at ${count - 1}"), ends)
        assertEquals("every unit, in order", (0 until count).map { "unit u:$it" }, log.filter { it.startsWith("unit") })
        val firstReady = log.indexOf(log.first { it.startsWith("state ${Player.STATE_READY}") })
        val waited = log.drop(firstReady).any { it.startsWith("state ${Player.STATE_BUFFERING}") }
        assertTrue("it waited (BUFFERING) after starting: $log", waited)
    }

    /** Plays [book] from unit 0 until ENDED (or [onStep] says stop); returns the transitions and states. */
    private suspend fun playThrough(
        book: BookUnits,
        scheduler: Scheduler,
        store: FakeSegmentStore,
        whileWaiting: suspend (WaitingPlaylist) -> Unit = {},
    ): List<String> {
        val events = Collections.synchronizedList(mutableListOf<String>())
        val done = CompletableDeferred<Unit>()
        lateinit var playlist: WaitingPlaylist
        withContext(Dispatchers.Main) {
            val p = WaitingPlaylist.player(context, sources(store) { playlist }).also { player = it }
            playlist = WaitingPlaylist(p, book, scheduler, 1)
            p.addListener(
                object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        events += "state $state at ${playlist.current}"
                        if (state == Player.STATE_ENDED) done.complete(Unit)
                    }

                    override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                        events += "item ${item?.mediaId}"
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        events += "error ${error.errorCodeName}"
                        done.complete(Unit)
                    }
                },
            )
            p.volume = 0f
            playlist.load(0)
            p.playWhenReady = true
        }
        whileWaiting(playlist)
        withTimeout(TIMEOUT_MS) { done.await() }
        return events.toList()
    }

    /** §4.3 / I1: at the end of a loaded part the player waits, then reads on when the next part loads. */
    @Test fun waitsAtTheEndOfAPartAndNeverEndsEarly() = runBlocking {
        val synth = FakeSynthesizer(realTimeFactor = 4.0, audible = true)
        val store = FakeSegmentStore(dir)
        val all = PlayUnits.of("doc", units(10), synth)
        val book = BookUnits(0, 1).also { it.append(0, all.take(5)) }
        val scheduler = Scheduler("doc", book, store, synth, scope, now = SystemClock::elapsedRealtime)
            .also { it.start() }
        val log = playThrough(book, scheduler, store) { playlist ->
            val state = suspend { withContext(Dispatchers.Main) { player?.playbackState } }
            val atPartEnd = suspend { withContext(Dispatchers.Main) { playlist.current } == 5 }
            waitFor(PART_WAIT_MS) { atPartEnd() && state() == Player.STATE_BUFFERING }
            kotlinx.coroutines.delay(HOLD_MS) // waiting for text: still BUFFERING, never ENDED
            check(state() == Player.STATE_BUFFERING) { "should still be waiting" }
            withContext(Dispatchers.Main) {
                book.append(1, all.drop(5))
                playlist.partsAdded()
            }
        }
        assertTrue("no player error: $log", log.none { it.startsWith("error") })
        val ends = log.filter { it.startsWith("state ${Player.STATE_ENDED}") }
        assertEquals("ENDED only at the last unit: $log", listOf("state ${Player.STATE_ENDED} at 9"), ends)
        val items = listOf("u:0", "u:1", "u:2", "u:3", "u:4", "p:1", "u:6", "u:7", "u:8", "u:9").map { "item $it" }
        assertEquals("the part's placeholder plays as its first unit", items, log.filter { it.startsWith("item") })
    }

    /** §7 step 3a (E-TTS-04): a unit the voice fails 3 times plays as silence and reading carries on. */
    @Test fun aSentenceTheVoiceCannotSayBecomesSilence() = runBlocking {
        val synth = FakeSynthesizer(realTimeFactor = 4.0, audible = true, failure = FakeSynthesizer.failOn(2, 3, 4))
        val store = FakeSegmentStore(dir)
        val units = PlayUnits.of("doc", units(6), synth)
        val book = units.asBook()
        val scheduler = Scheduler("doc", book, store, synth, scope, now = SystemClock::elapsedRealtime)
            .also { it.start() }
        val log = playThrough(book, scheduler, store)
        assertTrue("no player error: $log", log.none { it.startsWith("error") })
        assertEquals((0 until 6).map { "item u:$it" }, log.filter { it.startsWith("item") })
        val ends = log.filter { it.startsWith("state ${Player.STATE_ENDED}") }
        assertEquals(listOf("state ${Player.STATE_ENDED} at 5"), ends)
        assertEquals(setOf(units[2].key), scheduler.skipped)
        assertEquals(2, scheduler.gaveUp.value)
    }

    /** A segment source that records when each open starts and when it returns or gives up. */
    @OptIn(UnstableApi::class)
    private class Timed(private val inner: DataSource, private val opens: MutableList<Open>) : DataSource {
        class Open(val unitKey: String, val startNs: Long) {
            @Volatile var endNs = 0L
        }

        override fun open(dataSpec: DataSpec): Long {
            val open = Open(dataSpec.uri.lastPathSegment.orEmpty(), System.nanoTime()).also { opens += it }
            try {
                return inner.open(dataSpec)
            } finally {
                open.endNs = System.nanoTime()
            }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int) = inner.read(buffer, offset, length)

        override fun addTransferListener(transferListener: TransferListener) =
            inner.addTransferListener(transferListener)

        override fun getUri(): Uri? = inner.uri

        override fun close() = inner.close()
    }

    @OptIn(UnstableApi::class)
    @Test fun aSeekFreesAWaitingLoadWithin200ms() = runBlocking {
        val synth = FakeSynthesizer(realTimeFactor = 0.0001) // nothing becomes ready during the test
        val store = FakeSegmentStore(dir)
        val units = PlayUnits.of("doc", units(80), synth)
        val book = units.asBook()
        val scheduler = Scheduler("doc", book, store, synth, scope, now = SystemClock::elapsedRealtime)
            .also { it.start() }
        val opens = Collections.synchronizedList(mutableListOf<Timed.Open>())
        lateinit var playlist: WaitingPlaylist
        val real = sources(store) { playlist }
        withContext(Dispatchers.Main) {
            val timed = DataSource.Factory { Timed(real.createDataSource(), opens) }
            val p = WaitingPlaylist.player(context, timed).also { player = it }
            playlist = WaitingPlaylist(p, book, scheduler, 1)
            p.volume = 0f
            playlist.load(0)
            p.playWhenReady = true
        }
        waitFor { opens.any { it.unitKey == units[0].key.hex } }
        val latencies = mutableListOf<Pair<Long, Long>>()
        for (target in listOf(10, 20, 30, 5, 60, 40, 79, 0, 50, 25)) {
            val waiting = opens.filter { it.endNs == 0L }
            check(waiting.isNotEmpty()) { "a load should be waiting before the seek" }
            val seekNs = System.nanoTime()
            withContext(Dispatchers.Main) { playlist.seekTo(target) }
            val isNew = { o: Timed.Open -> o.unitKey == units[target].key.hex && o.startNs > seekNs }
            waitFor { waiting.all { it.endNs != 0L } && opens.any(isNew) }
            val freed = waiting.maxOf { it.endNs } - seekNs
            val started = opens.first(isNew).startNs - seekNs
            latencies += freed / NS_PER_MS to started / NS_PER_MS
        }
        android.util.Log.i("I13", "freed, started (ms): $latencies") // numbers only, for the task report
        val fast = latencies.all { (freedMs, startedMs) -> freedMs <= I13_MS && startedMs <= I13_MS }
        assertTrue("freed and started within 200 ms (ms): $latencies", fast)
    }

    private fun sources(store: FakeSegmentStore, playlist: () -> WaitingPlaylist) =
        AwaitingSegmentDataSource.Factory(store, { playlist().resolve(it) }) {}

    private fun List<PlayUnit>.asBook() = BookUnits(0, 0).also { it.append(0, this) }

    private suspend fun waitFor(condition: () -> Boolean) = withTimeout(WAIT_MS) {
        while (!condition()) kotlinx.coroutines.delay(POLL_MS)
    }

    private suspend fun waitFor(ms: Long, condition: suspend () -> Boolean) = withTimeout(ms) {
        while (!condition()) kotlinx.coroutines.delay(POLL_MS)
    }

    private companion object {
        const val TIMEOUT_MS = 90_000L
        const val PART_WAIT_MS = 30_000L
        const val HOLD_MS = 2_000L
        const val WAIT_MS = 5_000L
        const val POLL_MS = 5L
        const val I13_MS = 200L
        const val NS_PER_MS = 1_000_000L
    }
}
