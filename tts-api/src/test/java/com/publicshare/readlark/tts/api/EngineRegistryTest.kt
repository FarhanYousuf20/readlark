// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/** The ladder (ARCHITECTURE §11.1): the first available engine wins; none at all is E-TTS-03. */
class EngineRegistryTest {
    private class Fake(name: String, private val available: Boolean) : EngineProvider {
        override val engineId = EngineId(name)
        var created = 0

        override suspend fun isAvailable() = available

        override suspend fun create(): Synthesizer {
            created++
            return object : Synthesizer {
                override val engineId = this@Fake.engineId
                override val modelFingerprint = "fp"

                override suspend fun warmUp() = Unit

                override suspend fun synthesize(text: String, renderBand: Float, out: File) = SynthResult.Ok(0)

                override fun close() = Unit
            }
        }
    }

    @Test fun theFirstAvailableEngineWins() = runBlocking {
        val kokoro = Fake("kokoro-gpu", available = false)
        val system = Fake("system:tts", available = true)
        val choice = EngineRegistry(listOf(kokoro, system)).best() as EngineChoice.Ready
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId)
        assertEquals(0, kokoro.created)
        assertEquals(listOf(EngineId("system:tts")), EngineRegistry(listOf(kokoro, system)).available())
    }

    /** F05 Remove: a voice being removed is passed over without a notice; the last rung never is. */
    @Test fun aWithheldVoiceIsPassedOverQuietly() = runBlocking {
        val phonon = Fake("phonon-cpu", available = true)
        val system = Fake("system:tts", available = true)
        val registry = EngineRegistry(listOf(phonon, system))
        registry.withheld = setOf("phonon-cpu", "system:tts")
        val choice = registry.best() as EngineChoice.Ready
        assertEquals(EngineId("system:tts"), choice.synthesizer.engineId)
        assertEquals(null, choice.fellBack, "no E-TTS notice")
        assertEquals(0, phonon.created)
        registry.withheld = emptySet()
        assertEquals(EngineId("phonon-cpu"), (registry.best() as EngineChoice.Ready).synthesizer.engineId)
    }

    @Test fun noEngineAtAllIsReported() = runBlocking {
        assertEquals(EngineChoice.NoEngine, EngineRegistry(listOf(Fake("system:none", available = false))).best())
        assertEquals(EngineChoice.NoEngine, EngineRegistry(emptyList()).best())
    }
}
