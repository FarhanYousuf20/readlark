// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class FakeSegmentStoreTest {
    @TempDir lateinit var dir: File

    private val a = SegmentKey("aa")
    private val b = SegmentKey("bb")

    private fun tmpWav(name: String) = File(dir, "$name.tmp").also { TestWav.writeSilence(it, 1_000) }

    @Test fun awaitReadySuspendsUntilTheCommit() = runTest {
        val store = FakeSegmentStore(dir)
        store.markPending(a)
        val waiting = async { store.awaitReady(a) }
        runCurrent()
        assertFalse(waiting.isCompleted)
        assertEquals(SegmentState.Pending, store.state(a))

        store.commit(tmpWav("a"), a, SegmentMeta("doc", durationUs = 1_000_000, crc32 = 0))
        val ready = waiting.await()
        assertEquals(1_000_000, ready.durationUs)
        assertTrue(ready.file.isFile)
        assertFalse(File(dir, "a.tmp").exists()) // renamed into place, never copied (I2)
    }

    @Test fun evictionSparesPinnedSegments() {
        val store = FakeSegmentStore(dir)
        store.commit(tmpWav("a"), a, SegmentMeta("doc", 1_000_000, 0))
        store.commit(tmpWav("b"), b, SegmentMeta("doc", 1_000_000, 0))
        val pin = store.pin(a, PinReason.PLAYBACK_WINDOW)

        assertEquals(listOf(b), store.evictUnpinned()) // I3
        assertTrue(store.state(a) is SegmentState.Ready)
        assertEquals(SegmentState.Missing, store.state(b))

        pin.close()
        pin.close() // closing twice releases once
        assertFalse(store.isPinned(a))
        assertEquals(listOf(a), store.evictUnpinned())
    }
}
