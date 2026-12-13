// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** U23 (ARCHITECTURE §11.4, §11.5): two crashes in a row step the ladder down once. */
class EngineLadderTest {
    @TempDir lateinit var dir: File

    /** An engine whose calls fail as crashes while [crashing], or throw while [throwing]. */
    private class Engine(
        name: String,
        override val voice: String = name,
        private val starts: Boolean = true,
    ) : EngineProvider {
        override val engineId = EngineId(name)
        override val version = "app1/model1"
        var crashing = false
        var throwing = false
        val calls = mutableListOf<String>()

        override suspend fun isAvailable() = true

        override suspend fun create(): Synthesizer {
            check(starts) { "no start" }
            return object : Synthesizer {
                override val engineId = this@Engine.engineId
                override val modelFingerprint = "fp-${engineId.value}"

                override suspend fun warmUp() = Unit

                override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult {
                    calls += text
                    if (throwing) error("native said: $text")
                    return if (crashing) SynthResult.Failed(SynthFailure.CRASHED) else SynthResult.Ok(1)
                }

                override fun close() = Unit
            }
        }
    }

    private fun Synthesizer.say(text: String) = runBlocking { synthesize(text, 1f, File(dir, "out.wav")) }

    @Test fun u23TwoCrashesStepDownOnce() = runBlocking {
        val ledger = CrashLedger(dir)
        val kokoro = Engine("kokoro-gpu")
        val phonon = Engine("phonon-cpu")
        val system = Engine("system:tts")
        val registry = EngineRegistry(listOf(kokoro, phonon, system), ledger)

        val first = (registry.best() as EngineChoice.Ready).synthesizer as GuardedSynthesizer
        assertEquals(EngineId("kokoro-gpu"), first.engineId)
        kokoro.crashing = true
        first.say("one")
        assertFalse(first.retired, "one crash is not enough")
        first.say("two")
        assertTrue(first.retired, "two in a row retire it")

        val next = registry.best() as EngineChoice.Ready
        assertEquals(EngineId("phonon-cpu"), next.synthesizer.engineId, "one rung down, not two")
        assertEquals(FellBack.CRASHED, next.fellBack, "E-TTS-02")
        phonon.crashing = true
        next.synthesizer.say("three")
        assertFalse((next.synthesizer as GuardedSynthesizer).retired, "the new rung starts with a clean count")
    }

    @Test fun onlyCrashesInARowCount() {
        val ledger = CrashLedger(dir)
        val id = EngineId("kokoro-gpu")
        ledger.after(id, "v1", crashed = true)
        ledger.after(id, "v1", crashed = false)
        assertFalse(ledger.after(id, "v1", crashed = true))
        assertFalse(ledger.steppedDown(id, "v1"))
        assertTrue(ledger.after(id, "v1", crashed = true))
        assertTrue(ledger.steppedDown(id, "v1"))
        assertFalse(ledger.steppedDown(id, "v2"), "an app or model update brings it back")
        ledger.reset(id)
        assertFalse(ledger.steppedDown(id, "v1"), "Try again brings it back")
    }

    @Test fun aMarkerLeftBehindIsANativeCrash() {
        val id = EngineId("kokoro-gpu")
        CrashLedger(dir).before(id, "v1") // the process died here
        assertEquals(listOf(id), CrashLedger(dir).collect())
        CrashLedger(dir).before(id, "v1")
        CrashLedger(dir).collect()
        assertTrue(CrashLedger(dir).steppedDown(id, "v1"))
        assertEquals(emptyList<EngineId>(), CrashLedger(dir).collect(), "each marker counts once")
    }

    @Test fun anExceptionIsACrashAndNoTextIsKept() = runBlocking {
        val ledger = CrashLedger(dir)
        val kokoro = Engine("kokoro-gpu").apply { throwing = true }
        val synth = (EngineRegistry(listOf(kokoro), ledger).best() as EngineChoice.Ready).synthesizer
        assertEquals(SynthResult.Failed(SynthFailure.CRASHED), synth.say("A secret sentence"))
        val written = dir.walk().filter { it.isFile }.joinToString { it.readText() }
        assertFalse("secret" in written, "A6: no book text in the ledger")
    }

    @Test fun aNativeCrashWhileAModelLoadsIsCountedAndAStartClearsNothing() = runBlocking {
        // Crash and ANR audit, 9 Dec 2026: a start is inside the marker too.
        val id = EngineId("kokoro-gpu")
        val crashingStart = object : EngineProvider {
            override val engineId = id
            override val version = "app1/model1"
            override suspend fun isAvailable() = true
            override suspend fun create(): Synthesizer {
                // The process dies inside the native start: the marker is already written, nothing returns.
                assertTrue(File(dir, "markers").listFiles().orEmpty().isNotEmpty(), "marker written before the start")
                throw OutOfMemoryError("model too big") // and running out of memory is a failed start, not a crash
            }
        }
        val system = Engine("system:tts")
        val ledger = CrashLedger(dir)
        val choice = EngineRegistry(listOf(crashingStart, system), ledger).best() as EngineChoice.Ready
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId, "out of memory: the next rung")
        assertEquals(emptyList<EngineId>(), CrashLedger(dir).collect(), "a start that returned leaves no marker")

        // One crash counted while speaking, then the app restarts and the engine starts cleanly:
        ledger.before(id, "app1/model1")
        ledger.after(id, "app1/model1", crashed = true)
        val starts = Engine("kokoro-gpu")
        EngineRegistry(listOf(starts, system), ledger).best()
        ledger.before(id, "app1/model1")
        ledger.after(id, "app1/model1", crashed = true)
        assertTrue(ledger.steppedDown(id, "app1/model1"), "two crashes in a row, a start between them")
    }

    @Test fun gpuToCpuIsSilentButAVoiceChangeIsNot() = runBlocking {
        val ledger = CrashLedger(dir)
        val gpu = Engine("kokoro-gpu", voice = "kokoro", starts = false)
        val cpu = Engine("kokoro-cpu", voice = "kokoro")
        val system = Engine("system:tts")
        val same = EngineRegistry(listOf(gpu, cpu, system), ledger).best() as EngineChoice.Ready
        assertEquals(EngineId("kokoro-cpu"), same.synthesizer.engineId)
        assertNull(same.fellBack, "§11.5: the same voice, no notice")

        val registry = EngineRegistry(listOf(Engine("phonon-cpu", starts = false), system), ledger)
        val other = registry.best() as EngineChoice.Ready
        assertEquals(EngineId("system:tts"), other.synthesizer.engineId)
        assertEquals(FellBack.START_FAILED, other.fellBack, "E-TTS-01")
    }
}
