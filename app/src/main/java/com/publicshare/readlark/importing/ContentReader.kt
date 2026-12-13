// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.InputStream
import javax.inject.Inject

/** Reads a picked or shared file (A5 surface 1: untrusted). Never logs its name or URI. */
interface ContentReader {
    /** The bytes, or null if the provider gives none. May throw IOException or SecurityException. */
    fun open(uri: Uri): InputStream?

    /** The size the provider reports, if any. */
    fun size(uri: Uri): Long?

    /** The file name the provider reports, if any (F01 title fallback). */
    fun displayName(uri: Uri): String?
}

class AndroidContentReader @Inject constructor(@ApplicationContext private val context: Context) : ContentReader {
    override fun open(uri: Uri): InputStream? = context.contentResolver.openInputStream(uri)

    override fun size(uri: Uri): Long? = column(uri, OpenableColumns.SIZE) { c -> c.getLong(0) }

    override fun displayName(uri: Uri): String? = column(uri, OpenableColumns.DISPLAY_NAME) { c -> c.getString(0) }

    private fun <T> column(uri: Uri, name: String, read: (android.database.Cursor) -> T): T? = runCatching {
        context.contentResolver.query(uri, arrayOf(name), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) read(c) else null
        }
    }.getOrNull()
}
