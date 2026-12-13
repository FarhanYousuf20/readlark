// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments

import java.io.Closeable
import java.io.File

/** A content-addressed segment key: the SHA-256 hex of the inputs in ARCHITECTURE §8.3. */
@JvmInline
value class SegmentKey(val hex: String)

sealed interface SegmentState {
    data object Missing : SegmentState

    data object Pending : SegmentState

    data class Ready(val file: File, val durationUs: Long) : SegmentState
}

data class ReadySegment(val key: SegmentKey, val file: File, val durationUs: Long)

/** Why a segment must not be evicted (I3, ARCHITECTURE §8.4). Pins count up; each reason is one pin. */
enum class PinReason {
    /** In the playlist window: the playing book's current segment and the next 90 s (F09). */
    PLAYBACK_WINDOW,

    /** Within 60 s behind the playhead, so a skip back plays at once. */
    BEHIND_PLAYHEAD,

    /** Open in a `DataSource`: pinned in `open()`, released in `close()`. */
    OPEN_IN_DATA_SOURCE,
}

/** Releases its pin on [close]; closing twice releases once. */
interface PinHandle : Closeable {
    val key: SegmentKey
}

/** What the store keeps beside a segment's WAV (ARCHITECTURE §8.1). */
data class SegmentMeta(
    val docSha: String,
    val durationUs: Long,
    val crc32: Long,
    /** The engine that made it (A3 `voiceId`), so removing a voice removes its audio (F05). */
    val voiceId: String = "",
)

/**
 * The segment cache (A4 §3). [commit] is atomic (I2): a segment is either absent or complete.
 * [awaitReady] suspends and never blocks a thread. Pinned keys are never evicted (I3).
 */
interface SegmentStore {
    fun state(key: SegmentKey): SegmentState

    suspend fun awaitReady(key: SegmentKey): ReadySegment

    fun pin(key: SegmentKey, reason: PinReason): PinHandle

    fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta)

    /** The scheduler took [key]: it shows as Pending until [commit]. */
    fun markPending(key: SegmentKey)

    /** Where a writer must write [key]: beside its final file, so the commit's rename is atomic (§8.2). */
    fun tempFile(key: SegmentKey, docSha: String): File

    /** F09 free-space rule before writing [bytes] (U12). */
    fun reserve(bytes: Long): SpaceResult

    /**
     * I2 recovery: [key]'s file was found not whole on open, so it is forgotten and made again. Its
     * file goes now unless pinned (I3); a later commit replaces it in place either way.
     */
    fun discard(key: SegmentKey)
}

/** What a write may do (F09 free-space rule; U12). */
sealed interface SpaceResult {
    data object Ok : SpaceResult

    /** E-STO-01: older listening cache was cleared to make room. */
    data class Evicted(val bytes: Long) : SpaceResult

    /** E-STO-02: even clearing every unpinned segment would not make room; pause at the next sentence end. */
    data object Full : SpaceResult
}

