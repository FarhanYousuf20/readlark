// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.CancellationException
import com.publicshare.readlark.text.PIPELINE_VERSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * F03 position saving: the start of the unit being read, written in order on a background thread
 * (every sentence and every pause, so a write never holds up the player).
 */
class PositionSaver(private val host: PlaybackHost, scope: CoroutineScope) {
    private class Save(val docSha: String, val place: SavedPlace, val permille: Int)

    private val saves = Channel<Save>(Channel.UNLIMITED)

    init {
        // The last saves outlive the service's scope: it ends right after [close] (audit PB-17).
        scope.launch(Dispatchers.IO + NonCancellable) { for (s in saves) saveOne(s) }
    }

    // One failed save (the book removed meanwhile, which breaks its foreign key; a disk error) is logged
    // and the next one goes on: the saver must outlive it (crash and ANR audit, 9 Dec 2026).
    @Suppress("TooGenericExceptionCaught")
    private suspend fun saveOne(s: Save) {
        try {
            host.save(s.docSha, s.place, s.permille)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            host.log(ErrorGuard.EVENT, "area" to "position_save", "error" to ErrorGuard.name(e))
        }
    }

    /** Saves unit [unit] of [units]; nothing while the player waits for the next part. */
    fun save(book: BookInfo, units: BookUnits, unit: Int) {
        if (unit !in 0 until units.size) return
        val u = units[unit]
        val permille = (u.page.toLong() * PERMILLE / maxOf(1, book.pageCount)).toInt()
        saves.trySend(Save(book.docSha, Resume.placeOf(u, PIPELINE_VERSION), permille))
    }

    fun close() {
        saves.close()
    }

    private companion object {
        const val PERMILLE = 1000
    }
}
