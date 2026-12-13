// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import java.io.File

/**
 * [Transfer] through the system's `DownloadManager` (`foss`, ARCHITECTURE §14): it survives process
 * death, resumes with ranges and pauses for the network by itself. It cannot write into
 * `noBackupFilesDir`, so the file lands in app-specific external storage and [ModelInstaller] copies
 * it in. A plain GET with nothing but the URL (A4 §2). HTTPS only; [allowLoopbackHttp] lets debug
 * builds' device tests fetch from a mirror on the device itself.
 */
class DownloadManagerTransfer(
    private val context: Context,
    /** The system notification's title: the voice, never a book. */
    private val title: String,
    private val allowLoopbackHttp: Boolean = false,
) : Transfer {
    private val manager = context.getSystemService(DownloadManager::class.java)

    override fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long {
        require(url.startsWith(HTTPS) || (allowLoopbackHttp && url.startsWith(LOOPBACK))) { "mirrors are HTTPS only" }
        // A leftover of the same name would make the system pick "name-1": start clean.
        context.getExternalFilesDir(DIR)?.let { File(it, fileName).delete() }
        val request = DownloadManager.Request(Uri.parse(url))
            .setDestinationInExternalFilesDir(context, DIR, fileName)
            .setTitle(title)
            .setAllowedOverMetered(allowMobileData) // Wi-Fi only unless the listener allows mobile data
            .setAllowedOverRoaming(allowMobileData)
        return manager.enqueue(request)
    }

    override fun query(id: Long): TransferStatus? = row(id) { c ->
        val bytes = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
        val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
        val phase = when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
            DownloadManager.STATUS_PENDING -> TransferStatus.Phase.PENDING
            DownloadManager.STATUS_RUNNING -> TransferStatus.Phase.RUNNING
            DownloadManager.STATUS_SUCCESSFUL -> TransferStatus.Phase.SUCCESSFUL
            DownloadManager.STATUS_PAUSED -> when (reason) {
                DownloadManager.PAUSED_WAITING_FOR_NETWORK, DownloadManager.PAUSED_QUEUED_FOR_WIFI ->
                    TransferStatus.Phase.WAITING_FOR_NETWORK
                else -> TransferStatus.Phase.WAITING_TO_RETRY
            }
            else -> if (reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) {
                TransferStatus.Phase.FAILED_NO_SPACE
            } else {
                TransferStatus.Phase.FAILED
            }
        }
        TransferStatus(phase, bytes)
    }

    override fun fileOf(id: Long): File? = row(id) { c ->
        c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))?.let { Uri.parse(it).path }?.let(::File)
    }

    override fun remove(id: Long) {
        manager.remove(id)
    }

    private fun <T> row(id: Long, read: (Cursor) -> T?): T? =
        manager.query(DownloadManager.Query().setFilterById(id))?.use { c -> if (c.moveToFirst()) read(c) else null }

    private companion object {
        const val DIR = "downloads"
        const val HTTPS = "https://"
        const val LOOPBACK = "http://127.0.0.1:"
    }
}
