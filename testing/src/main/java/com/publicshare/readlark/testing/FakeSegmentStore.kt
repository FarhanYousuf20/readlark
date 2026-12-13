// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import com.publicshare.readlark.segments.PinHandle
import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.ReadySegment
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.SpaceResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * An in-memory [SegmentStore] over a folder (use a JUnit temp dir). [commit] renames the temp file
 * into place, so a segment is absent or complete (I2). [evictUnpinned] plays the LRU under storage
 * pressure: it deletes every ready segment that is not pinned (I3), and returns their keys.
 */
class FakeSegmentStore(private val dir: File) : SegmentStore {
    private val states = MutableStateFlow<Map<SegmentKey, SegmentState>>(emptyMap())
    private val pins = HashMap<SegmentKey, Int>()

    var commits = 0
        private set

    override fun state(key: SegmentKey): SegmentState = states.value[key] ?: SegmentState.Missing

    /** The synth host accepted work for [key] (the real store learns this from the scheduler). */
    override fun markPending(key: SegmentKey) {
        states.update { if (it[key] is SegmentState.Ready) it else it + (key to SegmentState.Pending) }
    }

    override suspend fun awaitReady(key: SegmentKey): ReadySegment {
        val ready = states.first { it[key] is SegmentState.Ready }[key] as SegmentState.Ready
        return ReadySegment(key, ready.file, ready.durationUs)
    }

    override fun pin(key: SegmentKey, reason: PinReason): PinHandle {
        synchronized(pins) { pins[key] = (pins[key] ?: 0) + 1 }
        return object : PinHandle {
            override val key = key
            private var open = true

            override fun close() {
                synchronized(pins) {
                    if (!open) return
                    open = false
                    val left = (pins[key] ?: 1) - 1
                    if (left == 0) pins.remove(key) else pins[key] = left
                }
            }
        }
    }

    fun isPinned(key: SegmentKey): Boolean = synchronized(pins) { key in pins }

    override fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta) {
        require(tmp.isFile) { "commit of a missing temp file" }
        val final = File(dir, "${key.hex}.wav")
        check(tmp.renameTo(final)) { "rename failed" }
        states.update { it + (key to SegmentState.Ready(final, meta.durationUs)) }
        commits++
    }

    override fun tempFile(key: SegmentKey, docSha: String): File = File(dir, "${key.hex}.tmp")

    /** Room to write is set by the test: [space] (Ok by default). */
    var space: SpaceResult = SpaceResult.Ok

    override fun reserve(bytes: Long): SpaceResult = space

    var discards = 0
        private set

    override fun discard(key: SegmentKey) {
        val gone = states.value[key]
        states.update { it - key }
        discards++
        if (gone is SegmentState.Ready && !isPinned(key)) gone.file.delete()
    }

    fun evictUnpinned(): List<SegmentKey> {
        val evicted = mutableListOf<SegmentKey>()
        states.update { current ->
            current.filter { (key, state) ->
                val keep = state !is SegmentState.Ready || isPinned(key)
                if (!keep) {
                    state.file.delete()
                    evicted += key
                }
                keep
            }
        }
        return evicted
    }
}
