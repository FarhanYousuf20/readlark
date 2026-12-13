// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** Crash and ANR audit: one failed position save (a book removed meanwhile) is logged; the next goes on. */
class PositionSaverTest {
    @Test fun aFailedSaveIsLoggedAndTheNextOneIsWritten() = runBlocking {
        val saved = mutableListOf<String>()
        val logged = mutableListOf<String>()
        val host = object : PlaybackHost {
            override suspend fun book(docSha: String): BookInfo? = null
            override suspend fun part(docSha: String, part: Int, first: Boolean) = emptyList<SpeechUnit>()
            override suspend fun savedPlace(docSha: String): SavedPlace? = null
            override suspend fun voice(): Synthesizer? = null
            override suspend fun lastListened(): String? = null
            override val hideTitle = flowOf(false)
            override suspend fun cover(title: String) = ByteArray(0)
            override val notificationIcon = 0

            override suspend fun save(docSha: String, place: SavedPlace, progressPermille: Int) {
                check(docSha != "removed") { "FOREIGN KEY constraint failed" }
                saved += docSha
            }

            override fun log(event: String, vararg props: Pair<String, Any?>) {
                logged += event + props.joinToString { "${it.first}=${it.second}" }
            }
        }
        val scope = CoroutineScope(SupervisorJob())
        val saver = PositionSaver(host, scope)
        val units = BookUnits(0, 0).apply {
            append(0, listOf(PlayUnit("u", PauseAfter.SENTENCE, 1, SegmentKey("k"), 0, 0, 0)))
        }
        saver.save(BookInfo("removed", "t", 1, 10), units, 0)
        saver.save(BookInfo("kept", "t", 1, 10), units, 0)
        withTimeout(WAIT_MS) { while (saved.isEmpty()) kotlinx.coroutines.delay(POLL_MS) }
        assertEquals(listOf("kept"), saved)
        // Lower case, as the diagnostics log keeps it (audit DS-14).
        assertEquals(listOf("error_caughtarea=position_save, error=illegalstateexception"), logged)
        scope.cancel()
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val POLL_MS = 10L
    }
}
