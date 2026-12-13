// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import android.content.Context
import android.os.storage.StorageManager
import java.io.File
import java.io.IOException

/** How many bytes the app may still write on the volume that holds the segments (§8.5). */
fun interface FreeSpace {
    fun allocatableBytes(): Long
}

/** `StorageManager.getAllocatableBytes()` for [dir]'s volume (§8.5); the plain free space if that fails. */
class StorageManagerSpace(context: Context, private val dir: File) : FreeSpace {
    private val storage = context.getSystemService(StorageManager::class.java)

    @Suppress("SwallowedException") // The fallback is the answer: usable space of the folder.
    override fun allocatableBytes(): Long = try {
        storage.getAllocatableBytes(storage.getUuidForPath(dir.apply { mkdirs() }))
    } catch (e: IOException) {
        dir.usableSpace
    }
}
