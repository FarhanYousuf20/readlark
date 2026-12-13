// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.SpaceResult
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

/**
 * P4-06 (ARCHITECTURE §8): U10 and I3 (eviction fuzz: nothing pinned is ever deleted, oldest
 * unpinned goes first, the cache stays within its budget), U11 and I2 (a writer killed at random
 * points never yields a ready segment; start-up clears what it left), U12 (the free-space rule).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SegmentIndexTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val root = File(context.noBackupFilesDir, "segments-test").apply { deleteRecursively() }
    private val db = Room.inMemoryDatabaseBuilder(context, SegmentIndexDatabase::class.java)
        .allowMainThreadQueries().build()
    private var free = PLENTY
    private var clock = 0L
    private fun index(
        budget: Long = SegmentIndex.CACHE_BUDGET_BYTES,
        floor: Long = SegmentIndex.FREE_SPACE_FLOOR_BYTES,
    ) = SegmentIndex(db, root, { free }, { clock }, budget, floor)

    @After fun close() {
        db.close()
        root.deleteRecursively()
    }

    private fun key(n: Int) = SegmentKey("k%04d".format(java.util.Locale.ROOT, n))

    /** Writes a whole segment of [pcmBytes] beside its final place, as a writer does, and commits it. */
    private fun SegmentIndex.write(
        key: SegmentKey,
        doc: String = DOC,
        pcmBytes: Int = SMALL,
        voice: String = "system:tts",
    ): File {
        clock++
        val tmp = tempFile(key, doc)
        tmp.writeBytes(Wav.header(pcmBytes) + ByteArray(pcmBytes))
        commit(tmp, key, SegmentMeta(doc, Wav.durationUs(pcmBytes.toLong()), 0, voice))
        return (state(key) as SegmentState.Ready).file
    }

    @Test fun aCommittedSegmentIsReadyAndAwaitersWake() = runTest {
        val index = index().apply { start() }
        val waiter = async { index.awaitReady(key(1)) }
        index.markPending(key(1))
        assertEquals(SegmentState.Pending, index.state(key(1)))
        val file = index.write(key(1))
        assertEquals(file, waiter.await().file)
        assertTrue(Wav.isComplete(file))
        assertEquals(1, db.segments().forDocument(DOC).size)
    }

    @Test fun u11AWriterKilledAtAnyPointNeverLeavesAReadySegment() = runTest {
        val random = Random(SEED)
        repeat(RUNS) { run ->
            val index = index().apply { start() }
            val k = key(run)
            val tmp = index.tempFile(k, DOC)
            val whole = Wav.header(SMALL) + ByteArray(SMALL) { it.toByte() }
            tmp.writeBytes(whole.copyOf(random.nextInt(0, whole.size))) // killed mid-write
            assertEquals(SegmentState.Missing, index.state(k))
            assertFalse(Wav.isComplete(tmp))
            // After a restart the leftover is gone and nothing is ready.
            val restarted = index().apply { start() }
            assertFalse("run $run: temp file survived", tmp.exists())
            assertEquals(SegmentState.Missing, restarted.state(k))
        }
    }

    @Test fun u11ATruncatedFileIsRefusedAtCommitAndDeleted() = runTest {
        val index = index().apply { start() }
        val tmp = index.tempFile(key(1), DOC)
        tmp.writeBytes(Wav.header(SMALL) + ByteArray(SMALL / 2))
        assertThrows(IncompleteSegmentException::class.java) {
            index.commit(tmp, key(1), SegmentMeta(DOC, 1, 0))
        }
        assertFalse(tmp.exists())
        assertEquals(SegmentState.Missing, index.state(key(1)))
    }

    @Test fun i2ATempFileElsewhereIsRefused() = runTest {
        val index = index().apply { start() }
        val elsewhere = File(context.cacheDir, "x.tmp").apply { writeBytes(Wav.header(0)) }
        assertThrows(IllegalArgumentException::class.java) { index.commit(elsewhere, key(1), SegmentMeta(DOC, 0, 0)) }
    }

    @Test fun startUpDropsRowsWithoutFilesAndFilesWithoutRows() = runTest {
        val first = index().apply { start() }
        val kept = first.write(key(1))
        val lost = first.write(key(2))
        lost.delete() // the file went, the row stayed
        val stray = File(kept.parentFile, "${key(3).hex}.wav").apply { writeBytes(Wav.header(0)) } // no row
        val restarted = index().apply { start() }
        assertTrue(restarted.state(key(1)) is SegmentState.Ready)
        assertEquals(SegmentState.Missing, restarted.state(key(2)))
        assertFalse(stray.exists())
        assertEquals(listOf(key(1).hex), db.segments().forDocument(DOC).map { it.segmentKey })
    }

    /** U10 and I3: random commits, pins and releases; nothing pinned is deleted, LRU order, budget kept. */
    @Test fun u10EvictionFuzz() = runTest {
        val random = Random(SEED)
        val budget = SMALL_TOTAL * BUDGET_SEGMENTS
        val index = index(budget = budget).apply { start() }
        val pins = mutableMapOf<SegmentKey, MutableList<com.publicshare.readlark.segments.PinHandle>>()
        val files = mutableMapOf<SegmentKey, File>()
        val heldReady = mutableSetOf<SegmentKey>()
        repeat(STEPS) { step ->
            val k = key(random.nextInt(KEYS))
            when (random.nextInt(4)) {
                0, 1 -> if (index.state(k) !is SegmentState.Ready) files[k] = index.write(k)
                2 -> if (pins.values.sumOf { it.size } < MAX_PINS) {
                    clock++
                    if (index.state(k) is SegmentState.Ready) heldReady += k
                    pins.getOrPut(k) { mutableListOf() } += index.pin(k, PinReason.entries.random(random))
                }
                else -> pins[k]?.removeLastOrNull()?.close()
            }
            val pinned = pins.filterValues { it.isNotEmpty() }.keys
            heldReady.retainAll(pinned)
            heldReady.forEach { p -> // I3: ready when pinned, so still ready and on disk while pinned
                assertTrue("step $step: pinned ${p.hex} left the index", index.state(p) is SegmentState.Ready)
                assertTrue("step $step: pinned ${p.hex} was deleted", files.getValue(p).exists())
            }
            // The newest segment is spared, so the budget holds whenever the pinned ones plus one fit.
            val pinnedBytes = pinned.filter { index.state(it) is SegmentState.Ready }.size * SMALL_TOTAL
            if (pinnedBytes + SMALL_TOTAL <= budget) {
                assertTrue("step $step: over budget", index.cacheBytes() <= budget)
            }
        }
        assertTrue("the fuzz evicted something", index.evictions.isNotEmpty())
    }

    @Test fun u10OldestUnpinnedGoesFirstAndPinnedStays() = runTest {
        val index = index(budget = SMALL_TOTAL * 3L).apply { start() }
        index.write(key(1))
        index.write(key(2))
        index.write(key(3))
        clock++
        val pin = index.pin(key(1), PinReason.PLAYBACK_WINDOW) // the oldest, but pinned (and now used)
        index.write(key(4))
        assertEquals(listOf(key(2)), index.evictions)
        assertTrue(index.state(key(1)) is SegmentState.Ready)
        pin.close()
        index.write(key(5)) // key 3 is now the least recently used
        assertEquals(listOf(key(2), key(3)), index.evictions)
    }

    @Test fun u12FreeSpaceRule() = runTest {
        val floor = SMALL_TOTAL * 10L
        val index = index(floor = floor).apply { start() }
        (1..4).forEach { index.write(key(it)) }
        val pin = index.pin(key(1), PinReason.PLAYBACK_WINDOW)

        free = floor + SMALL_TOTAL * 2L
        assertEquals(SpaceResult.Ok, index.reserve(SMALL_TOTAL.toLong()))

        free = floor + SMALL_TOTAL / 2 // the write would leave less than the floor: evict, oldest unpinned first
        val evicted = index.reserve(SMALL_TOTAL.toLong())
        assertEquals(SpaceResult.Evicted(SMALL_TOTAL.toLong()), evicted)
        assertEquals(listOf(key(2)), index.evictions)
        assertTrue(index.state(key(1)) is SegmentState.Ready)

        free = floor - SMALL_TOTAL * 5L // even every unpinned segment would not do: nothing is evicted
        assertEquals(SpaceResult.Full, index.reserve(SMALL_TOTAL.toLong()))
        assertEquals(listOf(key(2)), index.evictions)
        pin.close()
    }

    @Test fun removingABookDefersItsPinnedSegments() = runTest {
        val index = index().apply { start() }
        val playing = index.write(key(1))
        val other = index.write(key(2))
        val kept = index.write(key(3), doc = "other")
        val pin = index.pin(key(1), PinReason.OPEN_IN_DATA_SOURCE)
        assertEquals(SMALL_TOTAL.toLong(), index.removeDocument(DOC))
        assertTrue("pinned file stays while open", playing.exists())
        assertFalse(other.exists())
        pin.close()
        assertFalse("deleted when released", playing.exists())
        assertTrue(kept.exists())
        assertTrue(db.segments().forDocument(DOC).isEmpty())
    }

    /**
     * F05 Remove (F05-AT09): every segment the removed voice made goes, from any book, and its
     * measured rates; the one playing stays until released; other voices' audio is untouched.
     */
    @Test fun removingAVoiceTakesItsAudioAndRatesButNotThePlayingSegment() = runTest {
        val index = index().apply { start() }
        val playing = index.write(key(1), voice = KOKORO)
        val other = index.write(key(2), doc = "other", voice = KOKORO)
        val phone = index.write(key(3))
        db.capabilities().upsert(EngineCapabilityEntity(KOKORO, 10, "fp", 1.5f, 0, 1))
        db.capabilities().upsert(EngineCapabilityEntity("system:tts", 10, "", 2.0f, 0, 1))
        val pin = index.pin(key(1), PinReason.OPEN_IN_DATA_SOURCE)

        assertEquals(SMALL_TOTAL.toLong(), index.removeVoices(setOf(KOKORO)))
        assertFalse(other.exists())
        assertTrue("the segment playing stays while open", playing.exists())
        assertTrue(phone.exists())
        assertEquals(null, db.capabilities().latest(KOKORO, 10))
        assertEquals(2.0f, db.capabilities().latest("system:tts", 10)?.rCool)
        pin.close()
        assertFalse("deleted when released", playing.exists())
        assertTrue(index.state(key(3)) is SegmentState.Ready)
    }

    @Test fun clearingTheCacheKeepsPinnedSegments() = runTest {
        val index = index().apply { start() }
        index.write(key(1))
        index.write(key(2))
        val pin = index.pin(key(2), PinReason.PLAYBACK_WINDOW)
        assertEquals(SMALL_TOTAL.toLong(), index.clearUnpinned())
        assertEquals(SegmentState.Missing, index.state(key(1)))
        assertTrue(index.state(key(2)) is SegmentState.Ready)
        pin.close()
    }

    @Test fun aPinReleasedTwiceCountsOnce() = runTest {
        val index = index(budget = SMALL_TOTAL.toLong()).apply { start() }
        index.write(key(1))
        val a = index.pin(key(1), PinReason.PLAYBACK_WINDOW)
        val b = index.pin(key(1), PinReason.BEHIND_PLAYHEAD)
        a.close()
        a.close()
        index.write(key(2)) // over budget, but key 1 is still pinned by b and key 2 is the newest
        assertTrue(index.state(key(1)) is SegmentState.Ready)
        b.close()
        index.write(key(3)) // now key 1 (unpinned) and key 2 are older than key 3
        assertEquals(SegmentState.Missing, index.state(key(1)))
    }

    private companion object {
        const val KOKORO = "kokoro-cpu"
        const val DOC = "doc"
        const val SMALL = 1_000
        const val SMALL_TOTAL = SMALL + Wav.HEADER_BYTES
        const val PLENTY = Long.MAX_VALUE / 2
        const val SEED = 6
        const val RUNS = 60
        const val STEPS = 2_000
        const val KEYS = 40
        const val MAX_PINS = 8
        const val BUDGET_SEGMENTS = 10L
    }
}
