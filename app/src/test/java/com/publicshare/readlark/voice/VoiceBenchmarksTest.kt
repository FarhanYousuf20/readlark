// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import com.publicshare.readlark.segments.CapabilityStore
import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.tts.api.VoiceBenchmark
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** F05 benchmark, F05-AT06 on the JVM: when it runs, what it stores, its 15 s, and its holds. */
@OptIn(ExperimentalCoroutinesApi::class) // virtual time
class VoiceBenchmarksTest {
    @get:Rule val tmp = TemporaryFolder()

    private val saved = mutableListOf<Triple<String, Int, Double>>()
    private val store = object : CapabilityStore {
        override suspend fun rCool(engineId: String, fingerprint: String, bandTenths: Int): Double? =
            saved.lastOrNull { it.first == engineId && it.second == bandTenths }?.third

        override suspend fun save(engineId: String, fingerprint: String, bandTenths: Int, rCool: Double) {
            saved += Triple(engineId, bandTenths, rCool)
        }
    }
    private var holdNow: BenchmarkHold? = null
    private val lines = mutableListOf<BenchmarkLine>()

    /** A rung: starts in [startMs], then makes 2 s of audio per call at [r] times real time. */
    private class Rung(
        id: String,
        override val voice: String,
        private val r: Double,
        override var version: String = "1/sha",
        private val starts: Boolean = true,
        override val fingerprint: String? = "sha",
    ) : EngineProvider {
        override val engineId = EngineId(id)
        var startMs = START_MS
        var opened = 0

        override suspend fun isAvailable() = true

        override suspend fun create(): Synthesizer {
            delay(startMs)
            check(starts) { "cannot start" }
            opened++
            return object : Synthesizer {
                override val engineId = this@Rung.engineId
                override val modelFingerprint = "sha"

                override suspend fun warmUp() = Unit

                override suspend fun synthesize(text: String, renderBand: Float, out: java.io.File): SynthResult {
                    delay((AUDIO_MS / r).toLong())
                    return SynthResult.Ok(AUDIO_MS)
                }

                override fun close() = Unit
            }
        }
    }

    private var notCompatible = emptySet<String>()

    private fun TestScope.benchmarks(vararg rungs: Rung) = VoiceBenchmarks(
        registry = EngineRegistry(rungs.toList()),
        store = store,
        marks = BenchmarkMarks(tmp.newFolder()),
        hold = { holdNow },
        clockMs = { testScheduler.currentTime },
        scratch = tmp.root,
        scope = backgroundScope,
        log = { lines += it },
        startFailed = { it.engineId.value in notCompatible },
    )

    @Test fun measuresEachRungOnceAndStoresRPerBand() = runTest {
        val gpu = Rung("kokoro-gpu", "kokoro", r = 4.0)
        val cpu = Rung("kokoro-cpu", "kokoro", r = 1.2)
        val b = benchmarks(gpu, cpu, Rung("system:x", "system", r = 9.0))
        val start = testScheduler.currentTime
        val done = b.run("kokoro", force = false)!!
        val speaking = testScheduler.currentTime - start - 2 * START_MS // two engine starts, off the clock
        assertTrue("F05-AT06: 15 s or less of speaking", speaking <= VoiceBenchmark.TOTAL_MS)
        assertEquals(setOf("kokoro-gpu", "kokoro-cpu"), saved.map { it.first }.toSet())
        assertTrue("band 1.0 each", saved.all { it.second == 10 })
        assertEquals(4.0, store.rCool("kokoro-gpu", "sha", 10)!!, 1e-9)
        assertEquals("the voice's result is its best rung's", Tiers.liveLimitTenths(4.0), done.liveLimitTenths)
        assertTrue(done.measured && done.liveAt1x)
        assertEquals(listOf("kokoro-gpu", "kokoro-cpu"), lines.map { it.engine })
        assertEquals(done, b.state.value)
    }

    @Test fun eachFinishedRunIsPublishedAsAResult() = runTest {
        val b = benchmarks(Rung("kokoro-gpu", "kokoro", r = 4.0), Rung("phonon-cpu", "phonon", r = 1.0))
        val results = mutableListOf<BenchmarkState.Done>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { b.results.toList(results) }
        val kokoro = b.run("kokoro", force = false)!!
        assertNull("nothing due: no result", b.run("kokoro", force = false))
        val phonon = b.run("phonon", force = false)!!
        assertEquals(listOf(kokoro, phonon), results)
        assertTrue(kokoro.countsAsLive)
        assertFalse("Prepare-ahead only", phonon.countsAsLive)
    }

    @Test fun notAgainUntilTheAppOrModelChanges() = runTest {
        val gpu = Rung("kokoro-gpu", "kokoro", r = 4.0)
        val b = benchmarks(gpu)
        b.run("kokoro", force = false)
        assertNull("measured for this version", b.run("kokoro", force = false))
        assertEquals(1, gpu.opened)
        gpu.version = "2/sha" // an app update
        assertTrue(b.run("kokoro", force = false)!!.measured)
        assertTrue("Test again always runs", b.run("kokoro", force = true)!!.measured)
        assertEquals(3, gpu.opened)
    }

    @Test fun aPrepareAheadVoiceHasNoLiveLimit() = runTest {
        val done = benchmarks(Rung("phonon-cpu", "phonon", r = 1.0)).run("phonon", force = false)!!
        assertFalse("0.7 × 1.0 < 1 at 1.0x: Prepare-ahead only, not offered as the default", done.liveAt1x)
        assertEquals("still Live at slower speeds", 7, done.liveLimitTenths)
        assertTrue(done.measured)
    }

    @Test fun aSlowStartIsOffTheClockSoEveryRungIsMeasured() = runTest {
        // The owner's phone: Kokoro took about 9 s to start, which left its share no time to speak.
        val gpu = Rung("kokoro-gpu", "kokoro", r = 1.0).apply { startMs = SLOW_START_MS }
        val cpu = Rung("kokoro-cpu", "kokoro", r = 0.8).apply { startMs = SLOW_START_MS }
        val b = benchmarks(gpu, cpu)
        val job = b.testAgain("kokoro")
        advanceTimeBy(SLOW_START_MS / 2)
        assertEquals("VO3: Starting the voice…", BenchmarkState.Starting("kokoro"), b.state.value)
        job.join()
        val done = b.state.value as BenchmarkState.Done
        assertTrue("a real rate, not unmeasured-counts-as-Live", done.measured)
        assertFalse("1.0 x 0.7 < 1: not Live at 1.0x", done.countsAsLive)
        assertEquals(setOf("kokoro-gpu", "kokoro-cpu"), saved.map { it.first }.toSet())
        val speaking = lines.sumOf { it.speakMs }
        assertTrue("the log's speak_ms: on the 15 s clock only ($speaking ms)", speaking in 1..VoiceBenchmark.TOTAL_MS)
        assertTrue("its ms counts the starts too", lines.all { it.ms >= it.speakMs + SLOW_START_MS })
    }

    @Test fun aPausedBooksNaturalVoiceIsFreedBeforeTheTestStartsItsOwn() = runTest {
        // Owner, 9 Dec 2026: the test borrows the engine; two at once got the app killed at 862 MB.
        val order = mutableListOf<String>()
        val rung = object : EngineProvider by Rung("kokoro-gpu", "kokoro", r = 2.0) {
            override suspend fun create(): Synthesizer = Rung("kokoro-gpu", "kokoro", r = 2.0).create()
                .also { order += "started" }
        }
        val b = VoiceBenchmarks(
            registry = EngineRegistry(listOf(rung)), store = store, marks = BenchmarkMarks(tmp.newFolder()),
            hold = { holdNow }, clockMs = { testScheduler.currentTime }, scratch = tmp.root,
            scope = backgroundScope, beforeRun = { order += "freed" },
        )
        b.run("kokoro", force = false)
        assertEquals(listOf("freed", "started"), order)
    }

    @Test fun kokoroOnTheGpuThatWillNotStartIsNotCompatible() = runTest {
        // Kokoro runs only on the GPU (owner, 8 Dec 2026): a failed start after the download ends it here.
        notCompatible = setOf("kokoro-gpu")
        val b = benchmarks(Rung("kokoro-gpu", "kokoro", r = 4.0, starts = false))
        assertNull("no result to offer", b.run("kokoro", force = false))
        assertEquals(BenchmarkState.NotCompatible("kokoro"), b.state.value)
        assertTrue("nothing stored", saved.isEmpty())
        assertNull("logged as failed", lines.single().rates)
    }

    @Test fun aRungThatCannotStartIsLeftUnmeasuredAndTriedAgain() = runTest {
        val gpu = Rung("kokoro-gpu", "kokoro", r = 4.0, starts = false)
        val cpu = Rung("kokoro-cpu", "kokoro", r = 2.0)
        val b = benchmarks(gpu, cpu)
        val done = b.run("kokoro", force = false)!!
        assertEquals("the CPU rung is what this phone plays", Tiers.liveLimitTenths(2.0), done.liveLimitTenths)
        assertEquals(listOf("kokoro-cpu"), saved.map { it.first })
        assertNull(lines.first { it.engine == "kokoro-gpu" }.rates)
        b.run("kokoro", force = false)
        assertEquals("only the failed rung is due", listOf("kokoro-cpu"), saved.map { it.first })
    }

    @Test fun waitsWhileThePhoneIsHotAndSaysSo() = runTest {
        holdNow = BenchmarkHold.HOT
        val b = benchmarks(Rung("phonon-cpu", "phonon", r = 3.0))
        val job = b.testAgain("phonon")
        advanceTimeBy(10_000)
        assertEquals(BenchmarkState.Waiting("phonon", BenchmarkHold.HOT), b.state.value)
        assertTrue(saved.isEmpty())
        holdNow = null
        job.join()
        assertTrue((b.state.value as BenchmarkState.Done).measured)
    }

    @Test fun playStartedMidRunStopsItAndItRunsAgainLater() = runTest {
        val rung = Rung("phonon-cpu", "phonon", r = 3.0)
        val b = benchmarks(rung)
        val job = b.testAgain("phonon")
        advanceTimeBy(3_000)
        assertTrue(b.state.value is BenchmarkState.Running)
        holdNow = BenchmarkHold.PLAYING
        advanceTimeBy(5_000)
        assertEquals(BenchmarkState.Waiting("phonon", BenchmarkHold.PLAYING), b.state.value)
        assertTrue("nothing stored from the stopped run", saved.isEmpty())
        holdNow = null
        job.join()
        assertEquals(1, saved.size)
        assertEquals(2, rung.opened)
        assertFalse(job.isCancelled)
    }

    @Test fun nothingDueMeansNoWaitAndNoRun() = runTest {
        holdNow = BenchmarkHold.AWAY
        val b = benchmarks(Rung("system:x", "system", r = 3.0, fingerprint = null))
        b.watch(emptyFlow()).join() // the phone's voice has no fingerprint: never run on its own
        assertEquals(BenchmarkState.Idle, b.state.value)
    }

    private companion object {
        const val AUDIO_MS = 2_000L
        const val START_MS = 1_000L // the engine's start, before its share of the 15 s
        const val SLOW_START_MS = 9_000L
    }
}
