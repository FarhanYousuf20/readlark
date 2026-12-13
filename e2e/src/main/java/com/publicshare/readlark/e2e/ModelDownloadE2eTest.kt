// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest
import kotlin.random.Random

/**
 * P5-02: the voice download through the system's DownloadManager, from a mirror on the phone itself
 * ([ModelMirror]), as a release host would serve it: F05-AT03 to AT05, AT08, A5 AT-03. The model is
 * a seeded test blob; only its size and SHA-256 matter to the download. Debug builds only: the
 * hook starts it, and the debug network policy allows plain HTTP to 127.0.0.1. The app stays open
 * while it downloads: a cached app leaves the system download alone and installs on return.
 */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per acceptance test, plus the mirror and log helpers
class ModelDownloadE2eTest {
    private val device = Device()
    private val good = Random(SEED).nextBytes(BYTES)
    private val sha = sha256(good)
    private lateinit var mirror: ModelMirror

    @Before fun freshInstall() {
        device.clearApp()
        mirror = ModelMirror(
            mapOf(
                GOOD to good,
                FLIPPED to good.copyOf().also { it[BYTES / 2] = (it[BYTES / 2] + 1).toByte() },
                WRONG_HASH to Random(SEED + 1).nextBytes(BYTES), // the right size, the wrong bytes
            ),
        )
    }

    @After fun stop() {
        device.cancelDownload()
        device.forceStop()
        mirror.close()
    }

    private val model get() = "no_backup/models/$sha/$FILE"

    private fun installed() = device.appFileSize(model) == BYTES.toLong()

    private fun events() = Regex("model_download\\s.*").findAll(device.diagnostics()).map { it.value }.toList()

    private fun results() = events().map { line ->
        val result = Regex("result=(\\w+)").find(line)?.groupValues?.get(1)
        val mirror = Regex("mirror_index=(\\d+)").find(line)?.groupValues?.get(1)
        "$result@$mirror"
    }

    /** Starts the download, then opens the app, as the listener watching VO2 would: a cached app does not poll. */
    private fun start(vararg paths: String, bytes: Long = BYTES.toLong(), sha256: String = sha) {
        device.downloadTestModel(paths.map(mirror::url), bytes, sha256)
        device.launch()
    }

    @Test fun f05At03KilledAt40PercentTheDownloadGoesOnAndInstalls() {
        mirror.bytesPerSecond = SLOW_RATE
        start(GOOD)
        assertTrue("40% sent", device.within(SLOW_MS) { mirror.sent.get() >= BYTES * KILL_AT_PERCENT / PERCENT })
        assertTrue("not done yet", mirror.sent.get() < BYTES)
        device.ui.pressHome()
        device.killProcess()
        val atKill = mirror.sent.get()
        assertTrue("progress continues with the app dead", device.within(SLOW_MS) { mirror.sent.get() > atKill })
        assertTrue("the whole file was sent", device.within(SLOW_MS) { mirror.sent.get() >= BYTES })
        assertFalse("not installed while the app is dead", installed())

        device.launch() // the next start picks the job up
        assertTrue("installs and verifies", device.within(INSTALL_MS) { installed() })
        assertEquals(listOf("installed@0"), results())
        assertTrue("one host, one file", mirror.requests.all { it == GOOD })
        assertEquals("job cleared", -1, device.appFileSize(JOB))
    }

    @Test fun f05At04AFlippedByteIsDeletedAndTheNextMirrorIsUsed() {
        start(FLIPPED, GOOD)
        assertTrue("installs from the second mirror", device.within(INSTALL_MS) { installed() })
        assertEquals(listOf("damaged@0", "installed@1"), results())
        assertEquals(listOf(FLIPPED, GOOD), mirror.requests.toList())
        assertEquals("no half model left", -1, device.appFileSize("no_backup/models/$sha.tmp"))
    }

    @Test fun a5At03TheRightSizeWithTheWrongHashIsRejected() {
        start(WRONG_HASH, GOOD)
        assertTrue("installs from the second mirror", device.within(INSTALL_MS) { installed() })
        assertEquals(listOf("damaged@0", "installed@1"), results())
    }

    @Test fun f05At04DamagedOnTheLastMirrorTooGivesUpWithNothingKept() {
        start(FLIPPED, WRONG_HASH)
        assertTrue("both mirrors tried", device.within(INSTALL_MS) { results().size == 2 })
        SystemClock.sleep(SETTLE_MS)
        assertEquals(listOf("damaged@0", "damaged@1"), results())
        assertEquals("no model", -1, device.appFileSize("no_backup/models/$sha"))
        assertEquals("no half model", -1, device.appFileSize("no_backup/models/$sha.tmp"))
        assertEquals("job cleared", -1, device.appFileSize(JOB))
        assertEquals("no third try", 2, mirror.requests.size)
    }

    @Test fun f05At05TooLittleSpaceStartsNoDownload() {
        start(GOOD, bytes = HUGE, sha256 = sha256(byteArrayOf()))
        assertTrue("E-DL-01 logged", device.within(WAIT_MS) { results() == listOf("no_space@0") })
        SystemClock.sleep(SETTLE_MS)
        assertTrue("nothing requested", mirror.requests.isEmpty())
        assertEquals("no job", -1, device.appFileSize(JOB))
    }

    @Test fun cancelRemovesTheJobAndEveryPartialFile() {
        mirror.bytesPerSecond = SLOW_RATE
        start(GOOD)
        assertTrue("started", device.within(SLOW_MS) { mirror.sent.get() > 0 })
        device.cancelDownload()
        assertEquals("no job", -1, device.appFileSize(JOB))
        assertTrue("no partial file", device.within(WAIT_MS) { "$FILE" !in device.shell("ls $OUTSIDE") })
        assertFalse(installed())
    }

    @Test fun f05At08FiftyStartsWithTheModelInstalledDownloadNothing() {
        start(GOOD)
        assertTrue("installed", device.within(INSTALL_MS) { installed() })
        val before = mirror.requests.size
        repeat(STARTS) {
            device.launch()
            check(device.within(WAIT_MS) { device.foreground() == APP }) { "start ${it + 1} did not open" }
            device.forceStop()
        }
        device.launch()
        SystemClock.sleep(SETTLE_MS)
        assertEquals("zero new downloads", before, mirror.requests.size)
        assertEquals(listOf("installed@0"), results())
    }

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }

    private companion object {
        const val SEED = 52
        const val BYTES = 4 * 1024 * 1024
        const val FILE = "test-model.litertlm"
        const val GOOD = "v1/good.litertlm"
        const val FLIPPED = "v1/flipped.litertlm"
        const val WRONG_HASH = "v1/wrong.litertlm"
        const val JOB = "no_backup/models/download.json"
        const val OUTSIDE = "/sdcard/Android/data/$APP/files/downloads"
        const val SLOW_RATE = 256L * 1024 // 16 s for the whole file
        const val SLOW_MS = 40_000L
        const val INSTALL_MS = 60_000L
        const val WAIT_MS = 15_000L
        const val SETTLE_MS = 3_000L
        const val STARTS = 50
        const val KILL_AT_PERCENT = 40
        const val PERCENT = 100
        const val HUGE = 1L shl 50
    }
}
