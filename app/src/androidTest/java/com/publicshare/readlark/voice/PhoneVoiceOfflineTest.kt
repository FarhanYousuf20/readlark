// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.data.extract.AndroidPdfTextSource
import com.publicshare.readlark.data.extract.DevicePdfTextSource
import com.publicshare.readlark.data.extract.DocumentExtractor
import com.publicshare.readlark.data.extract.ExtractDatabase
import com.publicshare.readlark.data.extract.ExtractedPageStore
import com.publicshare.readlark.data.extract.TestPdfs
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import com.publicshare.readlark.segments.SegmentKey
import com.publicshare.readlark.segments.SegmentKeyInputs
import com.publicshare.readlark.segments.SegmentKeys
import com.publicshare.readlark.segments.SegmentMeta
import com.publicshare.readlark.segments.SegmentState
import com.publicshare.readlark.segments.index.SegmentIndex
import com.publicshare.readlark.segments.index.SegmentIndexDatabase
import com.publicshare.readlark.segments.index.Wav
import com.publicshare.readlark.text.PIPELINE_VERSION
import com.publicshare.readlark.text.TextPipeline
import com.publicshare.readlark.tts.api.AudioFormat
import com.publicshare.readlark.tts.api.EngineChoice
import com.publicshare.readlark.tts.api.EngineRegistry
import com.publicshare.readlark.tts.api.SynthResult
import com.publicshare.readlark.tts.system.SystemVoiceProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * F05-AT01, the voice half (P4-07): with the phone offline, a PDF's first sentences become whole
 * 24 kHz segments in the store, spoken by the phone's own voice. The "plays" half needs the player
 * (P4-08), which takes these same segments.
 */
@RunWith(AndroidJUnit4::class)
class PhoneVoiceOfflineTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "offline-test").apply { mkdirs() }
    private val extractDb = Room.inMemoryDatabaseBuilder(context, ExtractDatabase::class.java).build()
    private val segmentDb = Room.inMemoryDatabaseBuilder(context, SegmentIndexDatabase::class.java).build()

    @Before fun offline() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            shell("cmd connectivity airplane-mode enable")
        } else {
            shell("svc wifi disable")
            shell("svc data disable")
        }
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (connectivity.activeNetwork != null && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(POLL_MS)
        assertNull("the phone is offline", connectivity.activeNetwork)
    }

    @After fun online() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            shell("cmd connectivity airplane-mode disable")
        } else {
            shell("svc wifi enable")
            shell("svc data enable")
        }
        extractDb.close()
        segmentDb.close()
        dir.deleteRecursively()
    }

    @Test fun f05At01APdfsFirstSentencesBecomeSegmentsOffline() = runBlocking(Dispatchers.Default) {
        val pdf = File(dir, "book.pdf").also { TestPdfs.text(it, pages = PAGES, lines = LINES) }
        val store = ExtractedPageStore(extractDb.pages())
        val source = DevicePdfTextSource(AndroidPdfTextSource(context), PdfBoxTextSource(context))
        val extracted = runCatching {
            DocumentExtractor(source, store).extract(DOC, pdf.toURI()) {
                if (it.textReady) throw CancellationException("enough")
            }
        }
        assertTrue(extracted.exceptionOrNull() is CancellationException)
        val units = store.text(DOC, PAGES, 0..0, TextPipeline()).units.take(SENTENCES)
        assertEquals(SENTENCES, units.size)

        val voice = (EngineRegistry(listOf(SystemVoiceProvider(context))).best() as EngineChoice.Ready).synthesizer
        val index = SegmentIndex(segmentDb, File(dir, "segments"), { Long.MAX_VALUE }).apply { start() }
        try {
            units.forEach { unit ->
                val key = SegmentKey(
                    SegmentKeys.key(
                        SegmentKeyInputs(
                            DOC, SegmentKeys.textHash(unit.text), voice.engineId.value, BAND_TENTHS,
                            voice.modelFingerprint, PIPELINE_VERSION, AudioFormat.RENDER_VERSION,
                        ),
                    ),
                )
                val tmp = index.tempFile(key, DOC)
                val result = voice.synthesize(unit.text, BAND, tmp)
                assertTrue("unit ${unit.index}: $result", result is SynthResult.Ok)
                index.commit(tmp, key, SegmentMeta(DOC, (result as SynthResult.Ok).durationMs * MICROS_PER_MILLI, 0))
                val ready = index.state(key) as SegmentState.Ready
                assertTrue(Wav.isComplete(ready.file))
                assertTrue("speech lasts: ${ready.durationUs} us", ready.durationUs > MIN_US)
            }
        } finally {
            voice.close()
        }
    }

    private fun shell(command: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    private companion object {
        const val DOC = "offline-book"
        const val PAGES = 12
        const val LINES = 6
        const val SENTENCES = 3
        const val BAND = 1.0f
        const val BAND_TENTHS = 10
        const val MICROS_PER_MILLI = 1_000L
        const val MIN_US = 500_000L
        const val WAIT_MS = 15_000L
        const val POLL_MS = 200L
    }
}
