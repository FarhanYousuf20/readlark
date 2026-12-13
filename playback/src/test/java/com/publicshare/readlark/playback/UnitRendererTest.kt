// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentStore
import com.publicshare.readlark.segments.index.IncompleteSegmentException
import com.publicshare.readlark.testing.FakeSegmentStore
import com.publicshare.readlark.testing.FakeSynthesizer
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** I2 at commit: a segment found incomplete is a failed unit, asked for again, never a crash. */
class UnitRendererTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun anIncompleteSegmentAtCommitIsAFailedUnitNotACrash() = runTest {
        val fake = FakeSegmentStore(tmp.newFolder())
        val store = object : SegmentStore by fake {
            override fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta) = throw IncompleteSegmentException()
        }
        val synth = FakeSynthesizer(realTimeFactor = 10.0, audible = true)
        val unit = PlayUnits.of("doc", listOf(SpeechUnit(0, "A whole sentence.", emptyList(), 0, PauseAfter.SENTENCE, 17)), synth)[0]
        val renderer = UnitRenderer("doc", store, synth, { testScheduler.currentTime }) {}
        assertEquals(Render.FAILED, renderer.render(unit))
    }

    @Test fun aDatabaseErrorAtCommitIsAFailedUnitNotACrash() = runTest {
        // Crash and ANR audit: the index's database full (SQLiteFullException is a RuntimeException).
        val fake = FakeSegmentStore(tmp.newFolder())
        val store = object : SegmentStore by fake {
            override fun commit(tmp: File, key: SegmentKey, meta: SegmentMeta) = error("disk full")
        }
        val synth = FakeSynthesizer(realTimeFactor = 10.0, audible = true)
        val unit = PlayUnits.of("doc", listOf(SpeechUnit(0, "A whole sentence.", emptyList(), 0, PauseAfter.SENTENCE, 17)), synth)[0]
        val renderer = UnitRenderer("doc", store, synth, { testScheduler.currentTime }) {}
        assertEquals(Render.FAILED, renderer.render(unit))
    }
}
