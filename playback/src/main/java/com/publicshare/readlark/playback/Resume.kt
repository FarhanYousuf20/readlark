// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/** A saved place in the PDF (F03 `ReadingPosition`): where a unit starts, and the rules that made it. */
data class SavedPlace(val page: Int, val charOffset: Int, val pipelineVersion: Int)

/**
 * Where playback resumes (F03, ARCHITECTURE §9, U17). A place is saved as the start of a unit, so
 * with the same text rules a unit starts exactly there. After a `pipelineVersion` change the units
 * may be cut differently: the unit holding the place (the last one starting at or before it) is
 * within one sentence of it. Before every loaded unit, the first.
 */
object Resume {
    fun unitFor(units: BookUnits, saved: SavedPlace?): Int {
        if (saved == null || units.size == 0) return 0
        var low = 0
        var high = units.size - 1
        var found = 0
        while (low <= high) { // units are in reading order, so binary search on (page, charStart)
            val mid = (low + high) ushr 1
            if (startsAtOrBefore(units[mid], saved)) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    private fun startsAtOrBefore(unit: PlayUnit, saved: SavedPlace): Boolean =
        unit.page < saved.page || unit.page == saved.page && unit.charStart <= saved.charOffset

    /** The place to save for [unit]. */
    fun placeOf(unit: PlayUnit, pipelineVersion: Int) = SavedPlace(unit.page, unit.charStart, pipelineVersion)
}
