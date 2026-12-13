// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

/** F05 default voice (§11.3): the best voice Live at 1.0x, unless the listener chose one. */
class DefaultVoiceTest {
    private class Rung(id: String, override val voice: String, val rCool: Double?, val starts: Boolean = true) :
        EngineProvider {
        override val engineId = EngineId(id)

        override suspend fun isAvailable() = true

        override suspend fun create(): Synthesizer {
            check(starts) { "cannot start" }
            return object : Synthesizer {
                override val engineId = this@Rung.engineId
                override val modelFingerprint = "fp"

                override suspend fun warmUp() = Unit

                override suspend fun synthesize(text: String, renderBand: Float, out: File) = SynthResult.Ok(0)

                override fun close() = Unit
            }
        }
    }

    private suspend fun pick(chosen: String?, vararg ladder: Rung): EngineChoice.Ready {
        val registry = EngineRegistry(ladder.toList())
        val accept = DefaultVoice.accepting(chosen, registry.providers) { (it as Rung).rCool }
        return registry.best(accept) as EngineChoice.Ready
    }

    // Live at 1.0x needs 0.7 × R_cool ≥ 1.0, so R_cool ≥ 1/0.7 ≈ 1.43.
    private val kokoroSlow = arrayOf(
        Rung("kokoro-gpu", "kokoro", rCool = 1.2),
        Rung("kokoro-cpu", "kokoro", rCool = 0.9),
        Rung("phonon-cpu", "phonon", rCool = 4.0),
        Rung("system:tts", "system", rCool = null),
    )

    @Test fun aVoiceTooSlowAt1xIsPassedOverWithoutANotice() = runBlocking {
        val choice = pick(null, *kokoroSlow)
        assertEquals(EngineId("phonon-cpu"), choice.synthesizer.engineId)
        assertNull(choice.fellBack)
    }

    @Test fun theBestLiveVoiceWins() = runBlocking {
        val choice = pick(null, Rung("kokoro-gpu", "kokoro", 1.5), Rung("phonon-cpu", "phonon", 4.0))
        assertEquals(EngineId("kokoro-gpu"), choice.synthesizer.engineId)
    }

    @Test fun notMeasuredYetCountsAsLiveAt1x() = runBlocking {
        val choice = pick(null, Rung("kokoro-gpu", "kokoro", null), Rung("phonon-cpu", "phonon", 4.0))
        assertEquals(EngineId("kokoro-gpu"), choice.synthesizer.engineId)
    }

    @Test fun thePhonesVoiceIsAlwaysThere() = runBlocking {
        val choice = pick(null, Rung("kokoro-gpu", "kokoro", 0.5), Rung("system:tts", "system", 0.3))
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId)
    }

    @Test fun theListenersChoiceWinsEvenWhenSlow() = runBlocking {
        val choice = pick("kokoro", *kokoroSlow)
        assertEquals(EngineId("kokoro-gpu"), choice.synthesizer.engineId)
    }

    @Test fun aChosenLowerVoicePassesTheBetterOnesOver() = runBlocking {
        val choice = pick("system", Rung("kokoro-gpu", "kokoro", 3.0), Rung("system:tts", "system", null))
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId)
        assertNull(choice.fellBack)
    }

    @Test fun aChosenVoiceThatCannotStartFallsBackWithANotice() = runBlocking {
        val choice = pick(
            "kokoro",
            Rung("kokoro-gpu", "kokoro", 3.0, starts = false),
            Rung("phonon-cpu", "phonon", 4.0),
        )
        assertEquals(EngineId("phonon-cpu"), choice.synthesizer.engineId)
        assertEquals(FellBack.START_FAILED, choice.fellBack)
    }

    @Test fun aChosenVoiceNoLongerInstalledMeansTheDefaultRule() = runBlocking {
        val choice = pick("phonon", *kokoroSlow.filter { it.voice != "phonon" }.toTypedArray())
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId)
    }
}
