// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.play.core.assetpacks.model.AssetPackErrorCode
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import com.publicshare.readlark.models.DownloadError
import com.publicshare.readlark.models.DownloadPolicy
import com.publicshare.readlark.models.DownloadState
import com.publicshare.readlark.models.JobStore
import com.publicshare.readlark.models.ModelDownloader
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.ModelInstaller
import com.publicshare.readlark.models.ModelSources
import com.publicshare.readlark.models.ModelStore
import com.publicshare.readlark.voice.FakeAssetPackManager.Step
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random

/**
 * P5-03 (TEST_STRATEGY §6, A4 §2 "Play flavor"): the `play` flavor's AssetPackTransfer under the
 * same download contract as `foss`, on a fake asset pack manager: delivered and verified, a damaged
 * pack refused, Play's storage error, Play missing, its consent dialogs, and a process death.
 */
@OptIn(ExperimentalCoroutinesApi::class) // virtual time
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions") // one test per case of the contract, plus the step and dialog helpers
class AssetPackTransferTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "asset-pack-test")
    private val models = File(root, "models")
    private val good = Random(SEED).nextBytes(BYTES)
    private val entry = ModelEntry(
        id = "test-model", engine = "mediapipe", displayName = "Test", fileName = "test.litertlm",
        bytes = BYTES.toLong(), sha256 = sha(good), licence = "Apache-2.0", voices = emptyList(),
        minRamMb = 0, abis = emptyList(), mirrors = listOf("https://unused.invalid/test.litertlm"),
        playAssetPack = PACK,
    )
    private val play = FakeAssetPackManager(File(root, "play"))

    @Before fun clean() {
        root.deleteRecursively()
    }

    @After fun tidy() {
        root.deleteRecursively()
    }

    private fun TestScope.downloader() = ModelDownloader(
        transfer = AssetPackTransfer(play, listOf(entry)),
        installer = ModelInstaller(models),
        jobs = JobStore(File(models, "download.json")),
        store = ModelStore(models),
        freeBytes = { Long.MAX_VALUE },
        now = { testScheduler.currentTime },
        scope = backgroundScope,
        sources = ModelSources(AssetPackTransfer::sourcesOf),
    )

    private fun TestScope.settle() = advanceTimeBy(SETTLE_MS)

    private fun installed() = ModelStore(models).installed(entry)

    private fun downloading() = Step(AssetPackStatus.DOWNLOADING)

    private fun completed() = Step(AssetPackStatus.COMPLETED)

    @Test fun deliversAndVerifiesTheModel() = runTest {
        val steps = listOf(
            Step(AssetPackStatus.PENDING), downloading(), Step(AssetPackStatus.TRANSFERRING), completed(),
        )
        play.serve(PACK, entry.fileName, good, steps)
        val d = downloader()
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
        assertTrue("the verified bytes", installed()!!.readBytes().contentEquals(good))
        assertEquals(listOf(PACK), play.fetched)
        assertEquals("Play's copy goes once ours is in place", listOf(PACK), play.removed)
        assertFalse("job cleared", File(models, "download.json").exists())
    }

    @Test fun aDamagedPackIsDeletedAndIsEdl03() = runTest {
        val flipped = good.copyOf().also { it[BYTES / 2] = (it[BYTES / 2] + 1).toByte() }
        play.serve(PACK, entry.fileName, flipped, listOf(downloading(), completed()))
        val d = downloader()
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals("one source: E-DL-03 at once", DownloadState.Failed(DownloadError.Damaged), d.state.value)
        assertNull(installed())
        assertFalse(File(models, entry.sha256 + ".tmp").exists())
        assertEquals(listOf(PACK), play.removed)
    }

    @Test fun playsStorageErrorIsEdl01() = runTest {
        val full = Step(AssetPackStatus.FAILED, AssetPackErrorCode.INSUFFICIENT_STORAGE)
        play.serve(PACK, entry.fileName, good, listOf(downloading(), full))
        val d = downloader()
        d.start(entry, allowMobileData = false)
        settle()
        val noSpace = DownloadError.NoSpace(DownloadPolicy.neededMb(BYTES.toLong()))
        assertEquals(DownloadState.Failed(noSpace), d.state.value)
    }

    @Test fun noPlayStoreIsRetriedThenEdl04AndNeverACrash() = runTest {
        play.serve(PACK, entry.fileName, good, listOf(completed()))
        play.unavailable = true
        val d = downloader()
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
        assertNull(installed())
    }

    @Test fun playsDialogsAreOfferedAndNeverStall() = runTest {
        val wifi = Step(AssetPackStatus.WAITING_FOR_WIFI)
        val consent = Step(AssetPackStatus.REQUIRES_USER_CONFIRMATION)
        play.serve(PACK, entry.fileName, good, listOf(wifi, consent, downloading(), completed()))
        val d = downloader()
        d.start(entry, allowMobileData = false)
        advanceTimeBy(DownloadPolicy.STALL_MS * 2)
        val waiting = DownloadState.Waiting(network = true, done = 0, total = BYTES.toLong())
        assertEquals("E-DL-02, held, no stall", waiting, d.state.value)
        confirm(d)
        advanceTimeBy(DownloadPolicy.STALL_MS * 2)
        assertEquals("held for consent, no stall", DownloadState.NeedsConfirmation(0, BYTES.toLong()), d.state.value)
        confirm(d)
        settle()
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
        assertEquals("Play's own dialogs, in order", listOf("mobile data", "consent"), play.dialogs)
        assertEquals("one pack request throughout", listOf(PACK), play.fetched)
    }

    private fun confirm(d: ModelDownloader) =
        ActivityScenario.launch(ComponentActivity::class.java).use { it.onActivity(d::confirm) }

    @Test fun aProcessDeathResumesThePackWithoutFetchingAgain() = runTest {
        play.serve(PACK, entry.fileName, good, List(MIDWAY) { downloading() } + completed())
        downloader().start(entry, allowMobileData = false)
        advanceTimeBy(KILL_AT_MS)
        backgroundScope.coroutineContext[Job]!!.children.forEach { it.cancel() } // the process dies
        val next = downloader()
        next.resume()
        settle()
        assertEquals(DownloadState.Installed("test-model"), next.state.value)
        assertEquals("the same pack request went on", listOf(PACK), play.fetched)
    }

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }

    private companion object {
        const val PACK = "test_pack"
        const val SEED = 53
        const val BYTES = 256 * 1024
        const val MIDWAY = 20 // polls at 500 ms: 10 s of downloading, killed at 2 s
        const val KILL_AT_MS = 2_000L
        const val SETTLE_MS = 60 * 60_000L
    }
}
