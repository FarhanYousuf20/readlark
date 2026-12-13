// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** How an install ended. */
sealed interface InstallResult {
    data class Installed(val file: File) : InstallResult

    /** Wrong size or SHA-256: nothing kept (A5 T-03). */
    data object Damaged : InstallResult

    /** The copy could not be written (a full disk, say): nothing kept. */
    data object Failed : InstallResult
}

/**
 * A4 §2's install step: the downloaded file is copied into `models/<sha>.tmp/` while it is hashed,
 * synced, checked against the pinned size and SHA-256, and only then renamed to `models/<sha>/`.
 * Hashing the bytes as they are written, not the outside copy before, means the file that is
 * installed is the file that was checked, even if the outside copy changes meanwhile. A crash at any
 * step leaves no model or a whole one (I2); [sweep] clears what a crash left.
 */
class ModelInstaller(private val root: File) {
    @Suppress("SwallowedException") // a write failure is InstallResult.Failed; the path is never logged
    fun install(entry: ModelEntry, downloaded: File): InstallResult {
        val tmp = File(root, entry.sha256 + TMP).apply { deleteRecursively(); mkdirs() }
        val copy = File(tmp, entry.fileName) // MediaPipe tells the model type from the original name (§14)
        val sha = try {
            copyHashing(downloaded, copy)
        } catch (e: IOException) {
            null
        } finally {
            downloaded.delete()
        }
        val final = File(root, entry.sha256)
        val result = when {
            sha == null -> InstallResult.Failed
            copy.length() != entry.bytes || sha != entry.sha256 -> InstallResult.Damaged
            final.deleteRecursively() && tmp.renameTo(final) -> InstallResult.Installed(File(final, entry.fileName))
            else -> InstallResult.Failed
        }
        if (result !is InstallResult.Installed) tmp.deleteRecursively()
        return result
    }

    /** At start: half-made installs (`<sha>.tmp`) are removed. */
    fun sweep() {
        root.listFiles().orEmpty().filter { it.name.endsWith(TMP) }.forEach { it.deleteRecursively() }
    }

    private fun copyHashing(from: File, to: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER)
        from.inputStream().use { input ->
            FileOutputStream(to).use { output ->
                generateSequence { input.read(buffer).takeIf { it >= 0 } }.forEach { n ->
                    digest.update(buffer, 0, n)
                    output.write(buffer, 0, n)
                }
                output.fd.sync()
            }
        }
        return digest.digest().joinToString("") { String.format(java.util.Locale.ROOT, "%02x", it) }
    }

    private companion object {
        const val TMP = ".tmp"
        const val BUFFER = 1 shl 16
    }
}
