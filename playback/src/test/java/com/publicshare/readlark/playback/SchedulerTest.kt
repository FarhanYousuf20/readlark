// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.SpaceResult
import com.publicshare.readlark.testing.FakeSegmentStore
import com.publicshare.readlark.testing.FakeSynthesizer
import com.publicshare.readlark.text.PauseAfter
import com.publicshare.readlark.text.SpeechUnit
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** U15: the scheduler's priorities, stale work after a seek, and the §5.4 buffer bursts. */
/** The rig's units: 4 s of speech, then the 0.25 s sentence pause (Pacing), all of which plays. */
private const val PLAYED_PER_SPOKEN = (4.0 + Pacing.SENTENCE_PAUSE_MS / 1_000.0) / 4.0

class SchedulerTest {
    @get:Rule val tmp = TemporaryFolder()

    /** 60 characters each: 4 s of fake audio at 1x. */
    private fun units(count: Int) = List(count) {
        val text = "Unit ${it.toString().padStart(3, '0')} " + "x".repeat(51)
        SpeechUnit(it, text, emptyList(), 0, PauseAfter.SENTENCE, 60)
    }

    private class Rig(
        val scheduler: Scheduler,
        val synth: FakeSynthesizer,
        val store: FakeSegmentStore,
        val units: List<PlayUnit>,
    )

    @Suppress("LongParameterList") // a rig's settings, each with a default; tests name the ones they need
    private fun TestScope.rig(
        count: Int = 40,
        r: Double = 2.0,
        extra: (Int) -> Duration = { Duration.ZERO },
        failure: (Int) -> com.publicshare.readlark.tts.api.SynthFailure? = { null },
        gpu: Boolean = false,
        touch: TouchYield = TouchYield.NONE,
    ): Rig {
        val synth = FakeSynthesizer(
            realTimeFactor = r, extraDelay = extra, failure = failure, audible = true, usesGpu = gpu,
        )
        val store = FakeSegmentStore(tmp.newFolder())
        val units = PlayUnits.of("doc", units(count), synth)
        val scheduler = Scheduler("doc", units.asBook(), store, synth, backgroundScope, touch = touch) {
            testScheduler.currentTime
        }
        scheduler.start()
        return Rig(scheduler, synth, store, units)
    }

    private fun Rig.ran() = scheduler.log.map { it.first }

    private fun Rig.ready(unit: Int) = store.state(units[unit].key) is SegmentState.Ready

    @Test fun thePlayheadFirstThenTheWindowInOrder() = runTest {
        val rig = rig()
        rig.scheduler.seek(0)
        advanceTimeBy(25.seconds)
        assertEquals((0..11).toList(), rig.ran().take(12))
        assertEquals(Priority.P0_SEEK_TARGET, rig.scheduler.log[0].second)
        assertTrue(rig.scheduler.log.drop(1).all { it.second == Priority.P1_AHEAD })
    }

    @Test fun aSeekCancelsStaleWorkAndStartsAtTheTarget() = runTest {
        val rig = rig(extra = { 10.seconds })
        rig.scheduler.seek(0)
        advanceTimeBy(1.seconds)
        rig.scheduler.seek(20)
        advanceTimeBy(30.seconds)
        assertNull("unit 0 was cancelled and wrote nothing", rig.synth.calls[0].result)
        assertEquals(false, rig.ready(0))
        val after = rig.scheduler.log.drop(1)
        assertEquals(Triple(20, Priority.P0_SEEK_TARGET, 2L), after[0])
        assertEquals(listOf(21, 22), after.drop(1).take(2).map { it.first })
        assertTrue(rig.ready(20))
    }

    @Test fun aSeekToTheRunningUnitDoesNotCancelIt() = runTest {
        val rig = rig(extra = { 10.seconds })
        rig.scheduler.seek(0)
        advanceTimeBy(1.seconds)
        rig.scheduler.seek(0)
        advanceTimeBy(14.seconds)
        assertTrue(rig.ready(0))
        assertEquals(1, rig.synth.calls.count { it.text == rig.units[0].text })
    }

    @Test fun jumpingBackCostsNothing() = runTest {
        val rig = rig()
        rig.scheduler.seek(0)
        advanceTimeBy(13.seconds)
        rig.scheduler.seek(30)
        advanceTimeBy(3.seconds)
        rig.scheduler.seek(2)
        advanceTimeBy(1.seconds)
        assertTrue("units 0 to 5 are still ready", (0..5).all { rig.ready(it) })
        assertEquals(1, rig.synth.calls.count { it.text == rig.units[2].text })
    }

    @Test fun fillsToTheTargetThenIdlesThenRefillsBelowTheHysteresis() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.seek(0)
        advanceTimeBy(600.seconds)
        val first = rig.synth.calls.size
        // 90 s of listening at about 4.3 s a unit: the target is met near 22 units and it stops.
        assertTrue("stopped at $first", first in 21..24)
        rig.scheduler.advanceTo(3)
        advanceTimeBy(60.seconds)
        assertEquals("inside the hysteresis band it keeps idling", first, rig.synth.calls.size)
        rig.scheduler.advanceTo(10)
        advanceTimeBy(600.seconds)
        assertTrue("refilled after falling below target - 30 s", rig.synth.calls.size > first)
    }

    @Test fun chargingAndCoolFillsTheWholeDocument() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.synthesis = Synthesis.CHAPTER
        rig.scheduler.seek(0)
        advanceTimeBy(600.seconds)
        assertTrue((0 until 60).all { rig.ready(it) })
        assertEquals(Priority.P2_BACKGROUND, rig.scheduler.log.last().second)
    }

    /** §12, F04-AT06: CRITICAL stops synthesis, the playhead's unit included; cooler, it resumes. */
    @Test fun criticalStopsEverythingAndCoolingResumes() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.seek(0)
        advanceTimeBy(3.seconds)
        rig.scheduler.synthesis = Synthesis.STOP
        advanceTimeBy(2.seconds) // the unit in flight finishes
        val stopped = rig.synth.calls.size
        rig.scheduler.seek(40) // even the new playhead waits
        advanceTimeBy(120.seconds)
        assertEquals("nothing made while critical", stopped, rig.synth.calls.size)
        assertFalse(rig.ready(40))
        rig.scheduler.synthesis = Synthesis.NORMAL // MODERATE or cooler
        advanceTimeBy(10.seconds)
        assertTrue("resumes by itself", rig.ready(40))
    }

    /** §12: SEVERE keeps only the low watermark (20 s), not the 90 s target or the whole window. */
    @Test fun severeKeepsOnlyTheLowWatermark() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.synthesis = Synthesis.LOW_WATERMARK_ONLY
        rig.scheduler.seek(0)
        advanceTimeBy(600.seconds)
        val ahead = rig.scheduler.aheadSeconds()
        assertTrue("about 20 s ahead, not 90: $ahead", ahead >= BufferPolicy.LOW_WATERMARK_S && ahead < 30.0)
    }

    @Test fun aSeekFarAheadFillsTheNewWindow() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.seek(0)
        advanceTimeBy(600.seconds)
        rig.scheduler.seek(40) // ahead is 0 at 40; window 40..48 must fill
        advanceTimeBy(600.seconds)
        assertTrue(PlaylistWindow.range(40, 60).all { rig.ready(it) })
    }

    @Test fun aUnitThatKeepsFailingIsReportedAndSkipped() = runTest {
        val rig = rig(failure = FakeSynthesizer.failOn(0, 1, 2))
        rig.scheduler.seek(0)
        advanceTimeBy(30.seconds)
        assertEquals(0, rig.scheduler.gaveUp.value)
        assertEquals(listOf(0, 0, 0, 1), rig.ran().take(4))
        assertTrue(rig.ready(1))
    }

    /** Owner, 9 Dec 2026: a slow voice's target is at least the pre-roll, then the loop says it is idle. */
    @Test fun aSlowVoiceFillsThePreRollThenIdles() = runTest {
        val rig = rig(count = 50, r = 0.5) // 200 s left: the deficit target alone would stop near 130 s
        rig.scheduler.seek(0)
        advanceTimeBy(3_600.seconds)
        val ahead = rig.scheduler.aheadSeconds()
        val b = BufferPolicy.PRE_ROLL_STRETCH_S * (1 - 0.5 * PLAYED_PER_SPOKEN) // R counts the pauses too
        assertTrue("at least 300 x (1 - R) = $b s ahead: $ahead", ahead >= b)
        assertTrue("then idle, so a pre-roll wait ends", rig.scheduler.idle)
    }

    /** PB-01: a unit given up on plays silence, so it is no gap in what is ready ahead. */
    @Test fun aUnitGivenUpOnIsNoGapAhead() = runTest {
        val rig = rig(failure = FakeSynthesizer.failOn(1, 2, 3))
        rig.scheduler.seek(0)
        advanceTimeBy(120.seconds)
        assertEquals(1, rig.scheduler.gaveUp.value)
        assertTrue("counts past unit 1: ${rig.scheduler.aheadSeconds()}", rig.scheduler.aheadSeconds() > 30.0)
    }

    @Test fun stoppedSynthesisIsIdle() = runTest {
        val rig = rig(count = 60)
        rig.scheduler.synthesis = Synthesis.STOP
        rig.scheduler.seek(0)
        advanceTimeBy(5.seconds)
        assertTrue(rig.scheduler.idle)
    }

    @Test fun noRoomStopsWorkUntilRetried() = runTest {
        val rig = rig()
        rig.store.space = SpaceResult.Full
        rig.scheduler.seek(0)
        advanceTimeBy(30.seconds)
        assertEquals(SpaceResult.Full, rig.scheduler.space.value)
        assertEquals(0, rig.synth.calls.size)
        rig.store.space = SpaceResult.Ok
        rig.scheduler.retrySpace()
        advanceTimeBy(3.seconds)
        runCurrent()
        assertTrue(rig.ready(0))
    }

    /** Owner, 12 Dec 2026: a touch stops a GPU voice's sentence at once; none starts until 2 s after. */
    @Test fun aGpuVoiceStopsWhileTheScreenIsTouched() = runTest {
        val touch = TouchYield({ testScheduler.currentTime })
        val rig = rig(r = 1.0, gpu = true, touch = touch) // each unit takes 4 s to make
        rig.scheduler.seek(0)
        advanceTimeBy(2.seconds)
        touch.touched() // halfway through unit 0
        runCurrent()
        assertFalse("the sentence being made is dropped", rig.ready(0))
        assertNull(rig.synth.calls[0].result)
        advanceTimeBy(1_900.milliseconds)
        assertEquals("nothing starts while the finger was down under 2 s ago", 1, rig.synth.calls.size)
        advanceTimeBy(4_200.milliseconds)
        assertTrue("then it is made again", rig.ready(0))
        assertEquals("the same sentence", rig.synth.calls[0].text, rig.synth.calls[1].text)
    }

    @Test fun aCpuVoiceIgnoresTouches() = runTest {
        val touch = TouchYield({ testScheduler.currentTime })
        val rig = rig(r = 1.0, touch = touch)
        rig.scheduler.seek(0)
        advanceTimeBy(2.seconds)
        touch.touched()
        advanceTimeBy(2_100.milliseconds)
        assertTrue("made in its 4 s as if nothing happened", rig.ready(0))
        assertTrue("never dropped", rig.synth.calls[0].result is com.publicshare.readlark.tts.api.SynthResult.Ok)
    }

    @Test fun measuresR() = runTest {
        val rig = rig(r = 3.0)
        rig.scheduler.seek(0)
        advanceTimeBy(60.seconds)
        // R counts what plays (12 Dec 2026): each 4 s of speech plays with its 0.25 s pause after it.
        assertEquals(3.0 * PLAYED_PER_SPOKEN, rig.scheduler.rEwma.value, 0.01)
    }

    /**
     * U23 / F05-AT07 at the scheduler: a voice that crashes twice in a row retires once; its failures
     * do not count against the sentence (nothing is skipped), and after the switch the next voice
     * makes the re-keyed units while the ones already made stay made.
     */
    @Test fun aRetiredVoiceHandsOverWithoutSkippingAnything() = runTest {
        val ledger = com.publicshare.readlark.tts.api.CrashLedger(tmp.newFolder())
        var crashing = false
        val natural = FakeSynthesizer(
            realTimeFactor = 2.0,
            engineId = com.publicshare.readlark.tts.api.EngineId("phonon-cpu"),
            modelFingerprint = "phonon-1",
            failure = { if (crashing) com.publicshare.readlark.tts.api.SynthFailure.CRASHED else null },
            audible = true,
        )
        val guarded = com.publicshare.readlark.tts.api.GuardedSynthesizer(natural, ledger, "v1")
        val store = FakeSegmentStore(tmp.newFolder())
        val book = PlayUnits.of("doc", units(30), guarded).asBook()
        var retired = 0
        val scheduler = Scheduler("doc", book, store, guarded, backgroundScope, { retired++ }) {
            testScheduler.currentTime
        }
        scheduler.start()
        scheduler.seek(0)
        advanceTimeBy(8.seconds) // two units made with the natural voice
        val made = (0 until book.size).filter { store.state(book[it].key) is SegmentState.Ready }
        assertTrue("some audio buffered before the crashes: $made", made.size >= 2)

        crashing = true
        advanceTimeBy(30.seconds)
        assertEquals("retired once, however many calls failed", 1, retired)
        assertTrue(guarded.retired)
        assertTrue("a retired voice's failures skip nothing", scheduler.skipped.isEmpty())
        assertNull(scheduler.gaveUp.value)

        val phone = FakeSynthesizer(
            realTimeFactor = 2.0,
            engineId = com.publicshare.readlark.tts.api.EngineId("system:tts"),
            audible = true,
        )
        book.rekey { i, unit -> if (i in made) unit else PlayUnits.rekeyed("doc", unit, phone) }
        scheduler.switchVoice(phone)
        advanceTimeBy(30.seconds)
        assertTrue("the next voice makes the rest", phone.calls.isNotEmpty())
        assertTrue("made audio stays made", made.all { store.state(book[it].key) is SegmentState.Ready })
        val first = phone.calls.first().text
        assertEquals("the phone voice starts at the first unit not made", book[made.size].text, first)
    }
}
