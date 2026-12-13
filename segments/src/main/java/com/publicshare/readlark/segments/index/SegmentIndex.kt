// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import com.publicshare.readlark.segments.PinHandle
import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.ReadySegment
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentState as StoreState
import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.segments.EngineCapabilities
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.SpaceResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The segment store (ARCHITECTURE §8): `segments/<docSha>/<key>.wav` with a row each in
 * segindex.db. The only code that deletes segment files (CLAUDE.md).
 *
 * - I2: [commit] takes a temp file written beside its final place with the final WAV sizes, checks
 *   its length against the header, syncs it, renames it atomically, commits the row as READY and
 *   only then reports it ready. [start] clears what a crash left behind.
 * - I3: pins are counted per key; eviction and removal never delete a pinned segment. A pinned
 *   segment of a removed book is deleted when its last pin is released.
 * - LRU: ready segments stay at or under [budgetBytes], oldest access first among the unpinned.
 * - F09: [reserve] keeps [floorBytes] free after every write, evicting to make room (E-STO-01) or
 *   reporting that it cannot (E-STO-02).
 */
@Suppress("TooManyFunctions") // SegmentStore's operations plus F02's removal and F09's space rules, on one lock
class SegmentIndex(
    private val db: SegmentIndexDatabase,
    private val root: File,
    private val space: FreeSpace,
    private val now: () -> Long = System::currentTimeMillis,
    private val budgetBytes: Long = CACHE_BUDGET_BYTES,
    private val floorBytes: Long = FREE_SPACE_FLOOR_BYTES,
) : SegmentStore {
    private class Entry(
        val key: SegmentKey,
        val docSha: String,
        val size: Long,
        val durationUs: Long,
        var lastAccess: Long,
        val voiceId: String = "",
    )

    private val lock = Any()
    private val ready = HashMap<SegmentKey, Entry>()
    private val pending = HashSet<SegmentKey>()
    private val pins = HashMap<SegmentKey, Int>()
    private val doomed = HashSet<SegmentKey>()
    private val changes = MutableStateFlow(0L)
    private val startLock = Mutex()
    private var started = false
    private val dao get() = db.segments()

    /** Loads the index and clears what a crash left (§8.2 step 5). Safe to call again. */
    suspend fun start() = withContext(Dispatchers.IO) {
        startLock.withLock {
            if (!started) {
                recover()
                started = true
            }
        }
    }

    private fun recover() {
        root.walkTopDown().filter { it.isFile && it.extension == TMP }.forEach { it.delete() }
        val keep = mutableListOf<Entry>()
        val drop = mutableListOf<String>()
        dao.allBlocking().forEach { row ->
            val file = wavFile(row.docSha, SegmentKey(row.segmentKey))
            if (row.state == SegmentState.READY && Wav.isComplete(file)) {
                val key = SegmentKey(row.segmentKey)
                keep += Entry(key, row.docSha, file.length(), row.durationUs, row.lastAccessAt, row.voiceId)
            } else {
                drop += row.segmentKey
            }
        }
        if (drop.isNotEmpty()) deleteRows(drop)
        val known = keep.map { it.key.hex }.toSet()
        root.walkTopDown().filter { it.isFile && it.nameWithoutExtension !in known }.forEach { it.delete() }
        root.walkBottomUp().filter { it.isDirectory && it != root && it.list().isNullOrEmpty() }.forEach { it.delete() }
        synchronized(lock) { keep.forEach { ready[it.key] = it } }
        trimToBudget()
        changes.update { it + 1 }
    }

    /** Measured voice speeds in the same database (A3 EngineCapability). */
    fun capabilities(appVersionCode: Long): CapabilityStore = EngineCapabilities(db.capabilities(), appVersionCode)

    override fun state(key: SegmentKey): StoreState = synchronized(lock) {
        val entry = ready[key]
        when {
            entry != null -> StoreState.Ready(wavFile(entry.docSha, key), entry.durationUs)
            key in pending -> StoreState.Pending
            else -> StoreState.Missing
        }
    }

    /** The scheduler asked for [key]; it shows as Pending until [commit]. */
    override fun markPending(key: SegmentKey) {
        synchronized(lock) { if (key !in ready) pending += key }
        changes.update { it + 1 }
    }

    override suspend fun awaitReady(key: SegmentKey): ReadySegment {
        changes.first { state(key) is StoreState.Ready }
        val (file, duration) = synchronized(lock) {
            val entry = checkNotNull(ready[key])
            entry.lastAccess = now()
            wavFile(entry.docSha, key) to entry.durationUs
        }
        withContext(Dispatchers.IO) { dao.touchBlocking(key.hex, now()) }
        return ReadySegment(key, file, duration)
    }

    override fun pin(key: SegmentKey, reason: PinReason): PinHandle {
        synchronized(lock) {
            pins[key] = (pins[key] ?: 0) + 1
            ready[key]?.lastAccess = now()
        }
        return Pin(key)
    }

    fun isPinned(key: SegmentKey): Boolean = synchronized(lock) { key in pins }

    private inner class Pin(override val key: SegmentKey) : PinHandle {
        private var open = true

        override fun close() {
            val delete = synchronized(lock) {
                if (!open) return
                open = false
                val left = (pins[key] ?: 1) - 1
                if (left > 0) pins[key] = left else pins.remove(key)
                if (left <= 0 && doomed.remove(key)) take(listOf(key)) else emptyList()
            }
            // Its row stays until the next start's recovery drops it: a pin may close on the main thread,
            // where the database refuses work (audit DS-08 tried it; the book was unloaded).
            deleteFiles(delete)
        }
    }

    /** Where a writer must write [key]: beside its final file, so the rename is atomic (§8.2). */
    override fun tempFile(key: SegmentKey, docSha: String): File =
        File(folder(docSha).apply { mkdirs() }, "${key.hex}.$TMP")

    /**
     * Makes [tmp] the segment [key] (I2). Refuses a file that is not beside its final place or not
     * whole (it is deleted; the caller asks for the segment again).
     */
    override fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta) {
        val final = wavFile(meta.docSha, key)
        require(tmp.canonicalFile.parentFile == final.canonicalFile.parentFile) { "temp file not beside its segment" }
        if (!Wav.isComplete(tmp)) {
            tmp.delete()
            throw IncompleteSegmentException()
        }
        RandomAccessFile(tmp, "rw").use { it.fd.sync() }
        Files.move(tmp.toPath(), final.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        val at = now()
        dao.upsertBlocking(
            SegmentEntity(
                key.hex, meta.docSha, voiceId = meta.voiceId, renderBandTenths = 0, state = SegmentState.READY,
                sizeBytes = final.length(), durationUs = meta.durationUs, crc32 = meta.crc32,
                timingSource = TimingSource.ESTIMATED, lastAccessAt = at,
            ),
        )
        synchronized(lock) {
            ready[key] = Entry(key, meta.docSha, final.length(), meta.durationUs, at, meta.voiceId)
            pending -= key
        }
        changes.update { it + 1 }
        trimToBudget(spare = key)
    }

    /**
     * F09 free-space rule, before every write (U12): after writing [bytes], at least [floorBytes]
     * must stay free. If not, evict the oldest unpinned segments to make room (E-STO-01); if even
     * all of them would not be enough, evict nothing and report [SpaceResult.Full] (E-STO-02).
     */
    override fun reserve(bytes: Long): SpaceResult {
        val short = floorBytes - (space.allocatableBytes() - bytes)
        if (short <= 0) return SpaceResult.Ok // the common case: no scan of the cache (audit DS-09)
        val evictable = synchronized(lock) { ready.values.filter { it.key !in pins }.sumOf { it.size } }
        return when {
            evictable < short -> SpaceResult.Full
            else -> SpaceResult.Evicted(evictOldest { freed -> freed >= short })
        }
    }

    /** Bytes of all ready segments (ST2 "listening cache"). */
    fun cacheBytes(): Long = synchronized(lock) { ready.values.sumOf { it.size } }

    /** Bytes of [docSha]'s segments (F02 Details and the remove dialog). */
    suspend fun bytesFor(docSha: String): Long = withContext(Dispatchers.IO) {
        start()
        synchronized(lock) { ready.values.filter { it.docSha == docSha }.sumOf { it.size } }
    }

    /**
     * F02 Remove: every segment of [docSha]. Unpinned ones go now; a pinned one goes when its last
     * pin is released (I3). Rows go now, so a crash leaves only files that [start] clears. Safe to
     * repeat. Returns the bytes freed now.
     */
    suspend fun removeDocument(docSha: String): Long = withContext(Dispatchers.IO) {
        start()
        dao.deleteDocument(docSha)
        val gone = synchronized(lock) {
            val keys = ready.values.filter { it.docSha == docSha }.map { it.key }
            val (held, free) = keys.partition { it in pins }
            doomed += held
            take(free)
        }
        val bytes = gone.sumOf { it.size }
        deleteFiles(gone)
        File(root, docSha).takeIf { it.isDirectory && it.list().isNullOrEmpty() }?.delete()
        bytes
    }

    /**
     * F05 Remove a voice: every segment made by an engine in [voiceIds], and their measured rates (A3).
     * Unpinned ones go now; a pinned one (playing) when its last pin is released (I3). Returns the
     * bytes freed now.
     */
    suspend fun removeVoices(voiceIds: Set<String>): Long = withContext(Dispatchers.IO) {
        start()
        val gone = synchronized(lock) {
            val keys = ready.values.filter { it.voiceId in voiceIds }.map { it.key }
            val (held, free) = keys.partition { it in pins }
            doomed += held
            take(free)
        }
        deleteRows(gone.map { it.key.hex })
        voiceIds.forEach { db.capabilities().deleteEngine(it) }
        deleteFiles(gone)
        gone.sumOf { it.size }
    }

    /** F09 "Clear listening cache": every unpinned segment (I3). Returns the bytes freed. */
    fun clearUnpinned(): Long = evictOldest { false }

    /**
     * Keeps the cache at or under [budgetBytes] (NFR-SIZE-02), oldest unpinned first. The segment
     * just written ([spare]) is about to play, so it is never the one evicted for it: when pinned
     * segments fill the budget, the cache runs over by that one segment until a pin is released.
     */
    private fun trimToBudget(spare: SegmentKey? = null) {
        val total = cacheBytes() // once, not once per evicted segment (audit DS-09)
        evictOldest(spare) { freed -> total - freed <= budgetBytes }
    }

    /** Evicts unpinned segments, least recently used first, until [enough] says so; returns bytes freed. */
    private fun evictOldest(spare: SegmentKey? = null, enough: (Long) -> Boolean): Long {
        var freed = 0L
        val gone = mutableListOf<Entry>()
        if (enough(0)) return 0 // within budget: nothing to sort (audit DS-09)
        synchronized(lock) {
            val candidates = ready.values.filter { it.key !in pins && it.key != spare }.sortedBy { it.lastAccess }
            for (entry in candidates) {
                if (enough(freed)) break
                gone += take(listOf(entry.key))
                freed += entry.size
            }
        }
        if (gone.isNotEmpty()) {
            deleteRows(gone.map { it.key.hex })
            deleteFiles(gone)
            synchronized(evictions) {
                evictions += gone.map { it.key }
                while (evictions.size > KEPT_EVICTIONS) evictions.removeAt(0) // audit PB-22: bounded
            }
        }
        return freed
    }

    /** The last [KEPT_EVICTIONS] keys evicted, oldest first (for tests and diagnostics; never book data). */
    val evictions: MutableList<SegmentKey> = java.util.Collections.synchronizedList(mutableListOf())

    override fun discard(key: SegmentKey) {
        val gone = synchronized(lock) {
            pending -= key
            ready.remove(key)?.also { changes.update { it + 1 } }?.takeIf { key !in pins }
        }
        deleteRows(listOf(key.hex))
        gone?.let { deleteFiles(listOf(it)) }
    }

    /**
     * Deletes rows in chunks: Android 9 to 11's SQLite takes at most 999 values in one statement, and a
     * full cache holds more segments than that (audit DS-01).
     */
    private fun deleteRows(keys: List<String>) {
        if (keys.isEmpty()) return
        db.runInTransaction { keys.chunked(ROWS_PER_DELETE).forEach { dao.deleteBlocking(it) } }
    }

    /** Removes [keys] from the ready set (under [lock]); the caller deletes their files outside it. */
    private fun take(keys: List<SegmentKey>): List<Entry> {
        check(Thread.holdsLock(lock))
        val gone = keys.mapNotNull { ready.remove(it) }
        if (gone.isNotEmpty()) changes.update { it + 1 }
        return gone
    }

    private fun deleteFiles(entries: List<Entry>) {
        entries.forEach {
            wavFile(it.docSha, it.key).delete()
            File(folder(it.docSha), "${it.key.hex}.$JSON").delete()
        }
    }

    private fun folder(docSha: String): File {
        require(docSha.isNotEmpty() && docSha.none { it == '/' || it == '.' }) { "bad docSha" }
        return File(root, docSha)
    }

    private fun wavFile(docSha: String, key: SegmentKey) = File(folder(docSha), "${key.hex}.$WAV")

    companion object {
        /** Audit PB-22: how many evicted keys [evictions] keeps. */
        const val KEPT_EVICTIONS = 1_024

        /** Under SQLite's 999-value limit on Android 9 to 11. */
        private const val ROWS_PER_DELETE = 500

        /** [A] ARCHITECTURE §8.1, NFR-SIZE-02: the listening cache holds at most 300 MB. */
        const val CACHE_BUDGET_BYTES = 300L * 1024 * 1024

        /** F09 free-space rule: at least 200 MB stay free after every write. */
        const val FREE_SPACE_FLOOR_BYTES = 200L * 1024 * 1024

        private const val WAV = "wav"
        private const val JSON = "json"
        private const val TMP = "tmp"
    }
}

/** A temp file that is not a whole WAV was offered to [SegmentIndex.commit] (I2); it was deleted. */
class IncompleteSegmentException : IllegalStateException("incomplete segment")
