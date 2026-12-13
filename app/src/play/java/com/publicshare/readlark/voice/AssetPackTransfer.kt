// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.app.Activity
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.assetpacks.AssetPackException
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.model.AssetPackErrorCode
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import com.publicshare.readlark.models.ModelEntry
import com.publicshare.readlark.models.Transfer
import com.publicshare.readlark.models.TransferStatus
import com.publicshare.readlark.models.TransferStatus.Phase
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * [Transfer] over Play Asset Delivery (`play`, ARCHITECTURE §14, A4 §2): each model is an on-demand
 * pack named in the manifest. Play does the transport, resume and its own integrity check; the app
 * still verifies the size and SHA-256 when it copies the file in (A4 §2). A transfer id is the pack's
 * place in the manifest, so it means the same pack after a process death. Called off the main thread.
 */
class AssetPackTransfer(private val packs: AssetPackManager, manifest: List<ModelEntry>) : Transfer {
    private val entries = manifest.filter { it.playAssetPack != null }

    override fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long {
        val id = idOf(url.removePrefix(SCHEME))
        // A refused fetch is not thrown here: the next query reports why (no storage, Play missing).
        runCatching { await(packs.fetch(listOf(url.removePrefix(SCHEME)))) }
        return id
    }

    override fun query(id: Long): TransferStatus? {
        val pack = entryOrNull(id)?.playAssetPack ?: return null
        return runCatching { await(packs.getPackStates(listOf(pack))).packStates()[pack]?.let(::statusOf) }
            .getOrElse { e -> TransferStatus(failed((e as? AssetPackException)?.errorCode), 0) }
    }

    override fun fileOf(id: Long): File? = entryOrNull(id)?.let { entry ->
        packs.getPackLocation(entry.playAssetPack!!)?.assetsPath()
            ?.let { File(it, entry.fileName) }?.takeIf(File::isFile)
    }

    /** Cancels a fetch and deletes the pack: its copy is in `models/` by now, or not wanted. */
    override fun remove(id: Long) {
        val pack = entryOrNull(id)?.playAssetPack ?: return
        packs.cancel(listOf(pack))
        runCatching { await(packs.removePack(pack)) } // nothing installed is nothing to remove
    }

    /** Play's own dialogs: mobile data for a large pack, or a fetch that needs the listener's consent. */
    override fun confirm(id: Long, phase: Phase, activity: Activity): Boolean {
        when (phase) {
            Phase.WAITING_FOR_NETWORK -> packs.showCellularDataConfirmation(activity)
            Phase.NEEDS_CONFIRMATION -> packs.showConfirmationDialog(activity)
            else -> return false
        }
        return true
    }

    private fun statusOf(state: AssetPackState): TransferStatus {
        // While Play copies the pack in, bytes stop growing; its percentage keeps the stall rule fed.
        val bytes = state.bytesDownloaded() + state.transferProgressPercentage()
        val phase = when (state.status()) {
            AssetPackStatus.COMPLETED -> Phase.SUCCESSFUL
            AssetPackStatus.DOWNLOADING, AssetPackStatus.TRANSFERRING -> Phase.RUNNING
            AssetPackStatus.WAITING_FOR_WIFI -> Phase.WAITING_FOR_NETWORK
            AssetPackStatus.REQUIRES_USER_CONFIRMATION -> Phase.NEEDS_CONFIRMATION
            AssetPackStatus.FAILED -> failed(state.errorCode())
            AssetPackStatus.CANCELED -> Phase.FAILED
            else -> Phase.PENDING // PENDING, and NOT_INSTALLED or UNKNOWN just after a fetch: the stall rule watches
        }
        return TransferStatus(phase, bytes)
    }

    private fun failed(errorCode: Int?) =
        if (errorCode == AssetPackErrorCode.INSUFFICIENT_STORAGE) Phase.FAILED_NO_SPACE else Phase.FAILED

    private fun idOf(pack: String): Long {
        val index = entries.indexOfFirst { it.playAssetPack == pack }
        require(index >= 0) { "not a model pack" }
        return index + 1L
    }

    private fun entryOrNull(id: Long) = entries.getOrNull(id.toInt() - 1)

    /** Play's calls are IPC to the Play Store: wait for each, off the main thread, never for ever. */
    private fun <T> await(task: Task<T>): T = try {
        Tasks.await(task, TIMEOUT_S, TimeUnit.SECONDS)
    } catch (e: ExecutionException) {
        throw (e.cause as? AssetPackException) ?: IllegalStateException("Play asset call failed", e)
    } catch (e: TimeoutException) {
        throw IllegalStateException("Play asset call timed out", e)
    }

    companion object {
        /** A source in [ModelSources] for a pack: `pad:<pack name>`. */
        const val SCHEME = "pad:"
        private const val TIMEOUT_S = 30L

        /** The `play` flavor's sources: the model's pack, if it has one. */
        fun sourcesOf(entry: ModelEntry): List<String> = listOfNotNull(entry.playAssetPack?.let { SCHEME + it })
    }
}
