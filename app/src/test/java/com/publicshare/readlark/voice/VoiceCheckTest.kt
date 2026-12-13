// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.tts.api.EngineChoice
import com.publicshare.readlark.tts.api.EngineId
import com.publicshare.readlark.tts.api.EngineProvider
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** F05 "No system TTS installed": E-TTS-03 with Open settings, only when no engine exists at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceCheckTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val events = AppEvents()

    private fun provider(available: Boolean) = object : EngineProvider {
        override val engineId = EngineId("system:x")

        override suspend fun isAvailable() = available

        override suspend fun create(): Synthesizer = object : Synthesizer {
            override val engineId = EngineId("system:x")
            override val modelFingerprint = "x:1:v"

            override suspend fun warmUp() = Unit

            override suspend fun synthesize(text: String, renderBand: Float, out: File) = SynthResult.Ok(0)

            override fun close() = Unit
        }
    }

    @Test fun noEngineRaisesETts03() = runTest {
        val choice = VoiceCheck(EngineRegistry(listOf(provider(false))), events, context).engine()
        assertEquals(EngineChoice.NoEngine, choice)
        val dialog = events.events.first() as AppEvent.Dialog
        assertEquals(R.string.error_tts_03, dialog.message)
        assertEquals(R.string.action_open_settings, dialog.confirm)
    }

    @Test fun aWorkingEngineSaysNothing() = runTest {
        val choice = VoiceCheck(EngineRegistry(listOf(provider(true))), events, context).engine()
        assertTrue(choice is EngineChoice.Ready)
        assertNull(withTimeoutOrNull(QUIET_MS) { events.events.first() })
    }

    private companion object {
        const val QUIET_MS = 200L
    }
}
