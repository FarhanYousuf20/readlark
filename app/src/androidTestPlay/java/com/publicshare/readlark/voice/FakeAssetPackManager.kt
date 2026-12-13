// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import android.app.Activity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.assetpacks.AssetLocation
import com.google.android.play.core.assetpacks.AssetPackLocation
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.AssetPackStates
import com.google.android.play.core.assetpacks.model.AssetPackErrorCode
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import com.google.android.play.core.assetpacks.model.AssetPackStorageMethod
import java.io.File

/**
 * Play Asset Delivery without the Play Store (TEST_STRATEGY §6; the library ships no fake): each
 * pack walks through a scripted list of states, one per query, and on COMPLETED its file appears
 * under [root] as Play would leave it. As Play does, WAITING_FOR_WIFI and REQUIRES_USER_CONFIRMATION
 * hold until the listener accepts the matching dialog. Records every fetch, removal and dialog.
 */
@Suppress("TooManyFunctions") // the whole AssetPackManager interface, plus the script and its helpers
class FakeAssetPackManager(private val root: File) : AssetPackManager {
    /** One scripted step: a status and, for FAILED, its error code. */
    data class Step(val status: Int, val error: Int = AssetPackErrorCode.NO_ERROR)

    private class Pack(val fileName: String, val bytes: ByteArray, val steps: ArrayDeque<Step>, var at: Step? = null)

    private val packs = HashMap<String, Pack>()
    private val accepted = mutableSetOf<Int>()
    val fetched = mutableListOf<String>()
    val removed = mutableListOf<String>()
    val dialogs = mutableListOf<String>()

    /** Play cannot be reached: every call fails, as on a phone without the Play Store. */
    @Volatile var unavailable = false

    fun serve(pack: String, fileName: String, bytes: ByteArray, steps: List<Step>) {
        packs[pack] = Pack(fileName, bytes, ArrayDeque(steps))
    }

    private fun dir(pack: String) = File(root, pack)

    private fun <T> result(value: () -> T): Task<T> =
        if (unavailable) Tasks.forException(IllegalStateException("no Play Store")) else Tasks.forResult(value())

    override fun fetch(names: List<String>): Task<AssetPackStates> = result {
        fetched += names
        states(names, advance = false)
    }

    override fun getPackStates(names: List<String>): Task<AssetPackStates> = result { states(names, advance = true) }

    override fun removePack(name: String): Task<Void> {
        removed += name
        dir(name).deleteRecursively()
        packs[name]?.at = null
        return Tasks.forResult(null)
    }

    override fun cancel(names: List<String>): AssetPackStates = states(names, advance = false)

    override fun getPackLocation(name: String): AssetPackLocation? =
        packs[name]?.takeIf { it.at?.status == AssetPackStatus.COMPLETED }?.let { location(dir(name)) }

    override fun getPackLocations(): Map<String, AssetPackLocation> =
        packs.keys.mapNotNull { name -> getPackLocation(name)?.let { name to it } }.toMap()

    override fun showCellularDataConfirmation(activity: Activity): Task<Int> {
        dialogs += "mobile data"
        accepted += AssetPackStatus.WAITING_FOR_WIFI
        return Tasks.forResult(Activity.RESULT_OK)
    }

    override fun showConfirmationDialog(activity: Activity): Task<Int> {
        dialogs += "consent"
        accepted += AssetPackStatus.REQUIRES_USER_CONFIRMATION
        return Tasks.forResult(Activity.RESULT_OK)
    }

    override fun showCellularDataConfirmation(launcher: ActivityResultLauncher<IntentSenderRequest>) = false

    override fun showConfirmationDialog(launcher: ActivityResultLauncher<IntentSenderRequest>) = false

    override fun getAssetLocation(pack: String, asset: String): AssetLocation? = null

    override fun registerListener(listener: AssetPackStateUpdateListener) = Unit

    override fun unregisterListener(listener: AssetPackStateUpdateListener) = Unit

    override fun clearListeners() = Unit

    private fun states(names: List<String>, advance: Boolean): AssetPackStates {
        val map = names.associateWith { name ->
            val pack = packs.getValue(name)
            if (advance && pack.steps.isNotEmpty() && !held(pack.at)) pack.at = pack.steps.removeFirst()
            val step = pack.at ?: Step(AssetPackStatus.PENDING)
            if (step.status == AssetPackStatus.COMPLETED && !File(dir(name), "assets/${pack.fileName}").isFile) {
                File(dir(name), "assets").mkdirs()
                File(dir(name), "assets/${pack.fileName}").writeBytes(pack.bytes)
            }
            state(name, step, pack.bytes.size.toLong())
        }
        return object : AssetPackStates() {
            override fun totalBytes() = map.values.sumOf { it.totalBytesToDownload() }
            override fun packStates() = map
        }
    }

    /** A step waiting for a dialog the listener has not accepted yet. */
    private fun held(step: Step?) = step != null && step.status in WAITS_FOR_DIALOG && step.status !in accepted

    private fun state(name: String, step: Step, total: Long) = object : AssetPackState() {
        override fun name() = name
        override fun status() = step.status
        override fun errorCode() = step.error
        override fun bytesDownloaded() = when (step.status) {
            AssetPackStatus.DOWNLOADING -> total / 2
            AssetPackStatus.TRANSFERRING, AssetPackStatus.COMPLETED -> total
            else -> 0
        }
        override fun totalBytesToDownload() = total
        override fun transferProgressPercentage() = if (step.status == AssetPackStatus.COMPLETED) FULL else 0
        override fun updateAvailability() = 0
        override fun availableVersionTag() = ""
        override fun installedVersionTag() = ""
    }

    private fun location(dir: File) = object : AssetPackLocation() {
        override fun packStorageMethod() = AssetPackStorageMethod.STORAGE_FILES
        override fun path() = dir.path
        override fun assetsPath() = File(dir, "assets").path
    }

    private companion object {
        const val FULL = 100
        val WAITS_FOR_DIALOG = setOf(AssetPackStatus.WAITING_FOR_WIFI, AssetPackStatus.REQUIRES_USER_CONFIRMATION)
    }
}
