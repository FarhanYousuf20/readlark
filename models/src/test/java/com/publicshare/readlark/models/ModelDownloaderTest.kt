// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random

/**
 * The download contract on a fake system downloader (A4 §2, F05-AT03 to AT05, AT08, A5 AT-03 at
 * the unit level; the device tests run the same against a local mirror).
 */
@OptIn(ExperimentalCoroutinesApi::class) // virtual time
class ModelDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()

    private val good = Random(7).nextBytes(BYTES)
    private val flipped = good.copyOf().also { it[BYTES / 2] = (it[BYTES / 2] + 1).toByte() }
    private val entry = ModelEntry(
        id = "test-model", engine = "mediapipe", displayName = "Test", fileName = "test.litertlm",
        bytes = BYTES.toLong(), sha256 = sha(good), licence = "Apache-2.0", voices = emptyList(),
        minRamMb = 0, abis = emptyList(), mirrors = listOf(A, B), playAssetPack = null,
    )

    /** What a mirror does: serve these bytes (in [chunks] polls), fail, stall, or wait for a network. */
    private sealed interface Host {
        data class Serves(val bytes: ByteArray, val chunks: Int = 4) : Host
        data object Fails : Host
        data object Stalls : Host
        data object NoNetwork : Host
    }

    private inner class FakeTransfer(val hosts: MutableMap<String, Host>) : Transfer {
        private inner class Item(val url: String, var polls: Int = 0, var file: File? = null)

        private val items = HashMap<Long, Item>()
        private var next = 1L
        val requests = mutableListOf<String>()
        val removed = mutableListOf<Long>()
        var queries = 0

        override fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long {
            requests += url
            return next++.also { items[it] = Item(url) }
        }

        override fun query(id: Long): TransferStatus? {
            queries++
            val item = items[id] ?: return null
            item.polls++
            return when (val host = hosts.getValue(item.url)) {
                is Host.Serves -> {
                    val done = minOf(host.bytes.size.toLong(), host.bytes.size.toLong() * item.polls / host.chunks)
                    if (done < host.bytes.size) {
                        TransferStatus(TransferStatus.Phase.RUNNING, done)
                    } else {
                        item.file = item.file ?: File(tmp.root, "ext-$id").apply { writeBytes(host.bytes) }
                        TransferStatus(TransferStatus.Phase.SUCCESSFUL, done)
                    }
                }
                Host.Fails -> TransferStatus(TransferStatus.Phase.FAILED, 0)
                Host.Stalls -> TransferStatus(TransferStatus.Phase.RUNNING, STALLED_AT)
                Host.NoNetwork -> TransferStatus(TransferStatus.Phase.WAITING_FOR_NETWORK, STALLED_AT)
            }
        }

        override fun fileOf(id: Long): File? = items[id]?.file

        override fun remove(id: Long) {
            removed += id
            items.remove(id)?.file?.delete()
        }
    }

    private val models get() = File(tmp.root, "models")
    private val jobFile get() = File(models, "download.json")
    private val events = mutableListOf<Pair<String, Int>>()

    private fun TestScope.downloader(
        transfer: Transfer,
        free: Long = Long.MAX_VALUE,
        canPoll: () -> Boolean = { true },
        sources: ModelSources = ModelSources(ModelEntry::mirrors),
    ) = ModelDownloader(
            transfer, ModelInstaller(models), JobStore(jobFile), ModelStore(models), { free },
            { testScheduler.currentTime }, backgroundScope, sources,
            { _, _, result, _, mirror -> events += result to mirror }, canPoll,
        )

    /** The driver runs in backgroundScope, which advanceUntilIdle does not wait for: move time on instead. */
    private fun TestScope.settle() = advanceTimeBy(SETTLE_MS)

    private fun installed() = ModelStore(models).installed(entry)

    private fun results() = events.toList()

    @Test fun aGoodFileInstallsAndLeavesNothingBehind() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good), B to Host.Serves(good)))
        val d = downloader(transfer)
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
        assertTrue(installed()!!.readBytes().contentEquals(good))
        assertEquals(listOf(A), transfer.requests)
        assertFalse("job cleared", jobFile.exists())
        assertEquals(listOf("installed" to 0), results())
        assertTrue("no outside copy left", tmp.root.listFiles()!!.none { it.name.startsWith("ext-") })
    }

    @Test fun at03AFlippedByteOrAWrongHashIsDeletedAndTheNextMirrorIsUsed() = runTest {
        val sameSizeWrongHash = Random(8).nextBytes(BYTES)
        listOf(flipped, sameSizeWrongHash).forEach { bad ->
            models.deleteRecursively()
            events.clear()
            val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(bad), B to Host.Serves(good)))
            val d = downloader(transfer)
            d.start(entry, allowMobileData = false)
            settle()
            assertEquals(DownloadState.Installed("test-model"), d.state.value)
            assertEquals(listOf(A, B), transfer.requests)
            assertEquals(listOf("damaged" to 0, "installed" to 1), results())
            assertTrue(installed()!!.readBytes().contentEquals(good))
        }
    }

    @Test fun at04DamagedOnEveryMirrorIsEdl03OnlyAfterTheLast() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(flipped), B to Host.Serves(flipped)))
        val d = downloader(transfer)
        val seen = mutableListOf<DownloadState>()
        backgroundScope.launch { d.state.collect { seen += it } }
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.Damaged), d.state.value)
        assertEquals(1, seen.count { it is DownloadState.Failed }) // not after the first mirror
        assertTrue("Trying again after the first", seen.any { it is DownloadState.Downloading && it.retrying })
        assertNull(installed())
        assertFalse(File(models, entry.sha256).exists())
        assertFalse(File(models, entry.sha256 + ".tmp").exists())
    }

    @Test fun aFailingHostIsRetriedWithBackoffThenTheNextMirror() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Fails, B to Host.Fails))
        val d = downloader(transfer)
        d.start(entry, allowMobileData = false)
        advanceTimeBy(1_000)
        assertEquals(listOf(A), transfer.requests)
        advanceTimeBy(5_000)
        assertEquals("5 s later", 2, transfer.requests.size)
        advanceTimeBy(30_000)
        assertEquals("30 s later", 3, transfer.requests.size)
        advanceTimeBy(119_000)
        assertEquals("not before 2 min", 3, transfer.requests.size)
        advanceTimeBy(2_000)
        assertEquals(listOf(A, A, A, A, B), transfer.requests)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
        assertEquals(8, transfer.requests.size)
    }

    @Test fun aStallMovesToTheNextMirrorButWaitingForANetworkDoesNot() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.NoNetwork, B to Host.Serves(good)))
        val d = downloader(transfer)
        d.start(entry, allowMobileData = false)
        advanceTimeBy(10 * 60_000)
        val waiting = DownloadState.Waiting(network = true, done = STALLED_AT, total = BYTES.toLong())
        assertEquals("E-DL-02", waiting, d.state.value)
        assertEquals(listOf(A), transfer.requests)

        transfer.hosts[A] = Host.Stalls
        advanceTimeBy(DownloadPolicy.STALL_MS - 1_000)
        assertEquals(listOf(A), transfer.requests)
        settle()
        assertEquals(listOf(A, B), transfer.requests)
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
    }

    @Test fun aCachedProcessNeverCallsTheDownloaderAndTimeAwayIsNoStall() = runTest {
        var active = true
        val transfer = FakeTransfer(mutableMapOf(A to Host.Stalls, B to Host.Serves(good)))
        val d = downloader(transfer, canPoll = { active })
        d.start(entry, allowMobileData = false)
        advanceTimeBy(1_000)
        active = false
        val before = transfer.queries
        advanceTimeBy(10 * 60_000)
        assertEquals("no call while cached", before, transfer.queries)
        active = true
        advanceTimeBy(DownloadPolicy.STALL_MS - 5_000)
        assertEquals("ten minutes away is not a stall", listOf(A), transfer.requests)
        settle()
        assertEquals("a real stall still is", listOf(A, B), transfer.requests)
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
    }

    @Test fun aModelWithNoSourceForThisFlavorFailsAtOnce() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good)))
        val d = downloader(transfer, sources = { emptyList() })
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
        assertTrue(transfer.requests.isEmpty())
        assertFalse(jobFile.exists())
    }

    @Test fun aThrowingDownloaderIsAFailedTryNotACrash() = runTest {
        val throwing = object : Transfer {
            var calls = 0
            override fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long {
                calls++
                error("Play is not available")
            }
            override fun query(id: Long): TransferStatus? = null
            override fun fileOf(id: Long): File? = null
            override fun remove(id: Long) = Unit
        }
        val d = downloader(throwing)
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
        assertEquals("4 tries on each of 2 mirrors", 8, throwing.calls)
    }

    @Test fun aFailureWhileRecordingAFailureEndsTheDownloadNotTheApp() = runTest {
        // Crash and ANR audit: a try fails, and recording it fails too (the downloader refuses removal).
        val refusing = object : Transfer {
            override fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long = 7
            override fun query(id: Long): TransferStatus? = error("downloads provider gone")
            override fun fileOf(id: Long): File? = null
            override fun remove(id: Long) = error("removal refused")
        }
        val d = downloader(refusing)
        d.start(entry, allowMobileData = false)
        settle()
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
        assertFalse("no job left behind", jobFile.exists())
    }

    @Test fun aStartThatCannotBeginIsEdl04() = runTest {
        val d = ModelDownloader(
            FakeTransfer(mutableMapOf()), ModelInstaller(models), JobStore(jobFile), ModelStore(models),
            { error("free space unreadable") }, { testScheduler.currentTime }, backgroundScope,
            ModelSources(ModelEntry::mirrors), { _, _, _, _, _ -> }, { true },
        )
        d.start(entry, allowMobileData = false)
        assertEquals(DownloadState.Failed(DownloadError.AllFailed), d.state.value)
    }

    @Test fun waitingForTheListenersConsentIsNoStall() = runTest {
        var consent = true
        val inner = FakeTransfer(mutableMapOf(A to Host.Serves(good), B to Host.Serves(good)))
        val asking = object : Transfer by inner {
            override fun query(id: Long): TransferStatus? =
                if (consent) TransferStatus(TransferStatus.Phase.NEEDS_CONFIRMATION, 0) else inner.query(id)
        }
        val d = downloader(asking)
        d.start(entry, allowMobileData = false)
        advanceTimeBy(10 * 60_000)
        assertEquals(DownloadState.NeedsConfirmation(0, BYTES.toLong()), d.state.value)
        consent = false
        settle()
        assertEquals(DownloadState.Installed("test-model"), d.state.value)
        assertEquals("no stall, no second mirror", listOf(A), inner.requests)
    }

    @Test fun at05TooLittleSpaceIsEdl01AndNothingStarts() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good)))
        val d = downloader(transfer, free = DownloadPolicy.spaceNeeded(BYTES.toLong()) - 1)
        d.start(entry, allowMobileData = false)
        settle()
        val noSpace = DownloadError.NoSpace(DownloadPolicy.neededMb(BYTES.toLong()))
        assertEquals(DownloadState.Failed(noSpace), d.state.value)
        assertTrue(transfer.requests.isEmpty())
        assertFalse(jobFile.exists())
    }

    @Test fun at03AProcessDeathLosesNothing() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good, chunks = 10), B to Host.Serves(good)))
        val first = downloader(transfer)
        first.start(entry, allowMobileData = false)
        advanceTimeBy(1_600) // a few polls: part way
        assertTrue(first.state.value is DownloadState.Downloading)
        backgroundScope.coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.cancel() } // the process dies

        val second = downloader(transfer) // the next start
        second.resume()
        settle()
        assertEquals(DownloadState.Installed("test-model"), second.state.value)
        assertEquals("the same transfer went on: no new request", listOf(A), transfer.requests)
    }

    @Test fun at08StartsWithTheModelInstalledNeverDownload() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good)))
        downloader(transfer).start(entry, allowMobileData = false)
        settle()
        assertNotNull(installed())
        repeat(STARTS) {
            val d = downloader(transfer)
            d.resume()
            d.start(entry, allowMobileData = false) // even a tap on Download
            settle()
        }
        assertEquals("one download, ever", 1, transfer.requests.size)
    }

    @Test fun duplicateTapsAndCancel() = runTest {
        val transfer = FakeTransfer(mutableMapOf(A to Host.Serves(good, chunks = 100)))
        val d = downloader(transfer)
        d.start(entry, allowMobileData = false)
        advanceTimeBy(1_000)
        d.start(entry, allowMobileData = true)
        advanceTimeBy(1_000)
        assertEquals("a second tap is ignored", 1, transfer.requests.size)
        d.cancel()
        settle()
        assertEquals(DownloadState.Idle, d.state.value)
        assertEquals(listOf(1L), transfer.removed)
        assertFalse(jobFile.exists())
        assertNull(installed())
    }

    @Test fun aCrashMidInstallLeavesNoHalfModel() {
        File(models, entry.sha256 + ".tmp").apply { mkdirs() }.resolve(entry.fileName).writeBytes(good.copyOf(10))
        ModelInstaller(models).sweep()
        assertFalse(File(models, entry.sha256 + ".tmp").exists())
        assertNull(installed())
    }

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val BYTES = 64 * 1024
        const val STALLED_AT = 1_000L
        const val STARTS = 50
        const val SETTLE_MS = 60 * 60_000L
        const val A = "https://mirror-a.example/v1/test.litertlm"
        const val B = "https://mirror-b.example/v1/test.litertlm"
    }
}
