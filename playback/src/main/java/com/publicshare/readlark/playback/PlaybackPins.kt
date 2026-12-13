// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.PinHandle
import com.publicshare.readlark.segments.PinReason
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentStore

/** ARCHITECTURE §8.4 (I3): which units the playing book keeps pinned. Pure. */
object PinWindow {
    /** [A] F09: the playing book's next 90 s stay through Clear cache and eviction. */
    const val AHEAD_US = 90_000_000L

    /** [A] §8.4: and the last 60 s, so a skip back plays at once. */
    const val BEHIND_US = 60_000_000L

    /**
     * Units to pin ahead (the current one and those that start within 90 s of it) and behind
     * (within 60 s before it). Only ready units have a length; a gap ends the run, since what lies
     * past it has no known time yet.
     */
    fun of(playhead: Int, size: Int, durationUs: (Int) -> Long?): Pair<List<Int>, List<Int>> {
        val ahead = mutableListOf<Int>()
        var at = 0L
        var i = playhead
        while (i < size && at < AHEAD_US) {
            val d = durationUs(i) ?: break
            ahead += i
            at += d
            i++
        }
        val behind = mutableListOf<Int>()
        var back = 0L
        i = playhead - 1
        var d = if (i >= 0) durationUs(i) else null
        while (d != null && back + d <= BEHIND_US) {
            behind += i
            back += d
            i--
            d = if (i >= 0) durationUs(i) else null
        }
        return ahead to behind
    }
}

/** Holds the playing book's pins and moves them with the playhead (§8.4). Main thread. */
class BookPins(private val store: SegmentStore) {
    private val held = HashMap<Pair<SegmentKey, PinReason>, PinHandle>()

    /** Pins exactly [ahead] (playlist window) and [behind] (behind the playhead); releases the rest. */
    fun hold(ahead: List<SegmentKey>, behind: List<SegmentKey>) {
        val want = ahead.map { it to PinReason.PLAYBACK_WINDOW } + behind.map { it to PinReason.BEHIND_PLAYHEAD }
        val wanted = want.toSet()
        held.keys.filter { it !in wanted }.forEach { held.remove(it)?.close() }
        want.forEach { k -> if (k !in held) held[k] = store.pin(k.first, k.second) }
    }

    fun release() {
        held.values.forEach(PinHandle::close)
        held.clear()
    }
}
