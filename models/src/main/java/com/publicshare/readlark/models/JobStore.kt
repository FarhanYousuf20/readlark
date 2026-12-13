// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** The one download in flight: what it fetches, from which mirror, which try, and its system id. */
data class DownloadJob(
    val entry: ModelEntry,
    val mirror: Int,
    val attempt: Int,
    val transferId: Long?,
    /** Wall time before which the next try must not start (backoff). */
    val retryAt: Long,
    val allowMobileData: Boolean,
    val startedAt: Long,
    /** The last file from an earlier mirror was damaged: "Trying again." */
    val lastDamaged: Boolean = false,
)

/**
 * The job, saved in `noBackupFilesDir/models/download.json` (never backed up, I9) and replaced
 * whole by an atomic rename, so a process death mid-write leaves the old job or the new one. It holds
 * the model's manifest entry, mirror URLs and system ids: no book data.
 */
class JobStore(private val file: File) {
    fun load(): DownloadJob? = synchronized(this) { read() }

    fun save(job: DownloadJob) = synchronized(this) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use {
            it.write(json(job).toString().toByteArray())
            it.fd.sync()
        }
        if (!tmp.renameTo(file)) throw IOException("job not saved")
    }

    fun clear() = synchronized(this) { file.delete(); Unit }

    @Suppress("SwallowedException") // an unreadable job is no job: the listener can start again
    private fun read(): DownloadJob? = try {
        file.takeIf { it.isFile }?.readText()?.let { parse(JSONObject(it)) }
    } catch (e: IOException) {
        null
    } catch (e: org.json.JSONException) {
        null
    }

    private fun json(job: DownloadJob) = JSONObject()
        .put("entry", entry(job.entry))
        .put("mirror", job.mirror)
        .put("attempt", job.attempt)
        .put("transferId", job.transferId ?: NONE)
        .put("retryAt", job.retryAt)
        .put("allowMobileData", job.allowMobileData)
        .put("startedAt", job.startedAt)
        .put("lastDamaged", job.lastDamaged)

    private fun parse(o: JSONObject) = DownloadJob(
        entry = entry(o.getJSONObject("entry")),
        mirror = o.getInt("mirror"),
        attempt = o.getInt("attempt"),
        transferId = o.getLong("transferId").takeIf { it != NONE },
        retryAt = o.getLong("retryAt"),
        allowMobileData = o.getBoolean("allowMobileData"),
        startedAt = o.getLong("startedAt"),
        lastDamaged = o.optBoolean("lastDamaged"),
    )

    private fun entry(e: ModelEntry) = JSONObject()
        .put("id", e.id).put("engine", e.engine).put("displayName", e.displayName).put("fileName", e.fileName)
        .put("bytes", e.bytes).put("sha256", e.sha256).put("licence", e.licence)
        .put("voices", JSONArray(e.voices)).put("minRamMb", e.minRamMb).put("abis", JSONArray(e.abis))
        .put("mirrors", JSONArray(e.mirrors)).put("playAssetPack", e.playAssetPack ?: "")

    private fun entry(o: JSONObject) = ModelEntry(
        id = o.getString("id"),
        engine = o.getString("engine"),
        displayName = o.getString("displayName"),
        fileName = o.getString("fileName"),
        bytes = o.getLong("bytes"),
        sha256 = o.getString("sha256"),
        licence = o.getString("licence"),
        voices = strings(o.getJSONArray("voices")),
        minRamMb = o.getInt("minRamMb"),
        abis = strings(o.getJSONArray("abis")),
        mirrors = strings(o.getJSONArray("mirrors")),
        playAssetPack = o.optString("playAssetPack").ifBlank { null },
    )

    private fun strings(a: JSONArray) = (0 until a.length()).map(a::getString)

    private companion object {
        const val NONE = -1L
    }
}
