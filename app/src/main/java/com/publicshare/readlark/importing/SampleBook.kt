// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * The bundled sample book (F11: "added like any book and removable"): `assets/sample/the-quiet-engine.pdf`,
 * original text dedicated to the public domain (CC0). It is written to the cache and imported through
 * the normal path, so it gets a docSha, a row, extraction and Remove like any other book.
 */
class SampleBook @Inject constructor(@ApplicationContext private val context: Context) {
    /** The sample as a file to import, or null if it cannot be written. */
    @Suppress("SwallowedException") // A failed write simply means no sample this time.
    suspend fun file(): File? = withContext(Dispatchers.IO) {
        val out = File(context.cacheDir, "sample/$FILE_NAME")
        try {
            out.parentFile?.mkdirs()
            context.assets.open(ASSET).use { input -> out.outputStream().use { input.copyTo(it) } }
            out
        } catch (e: IOException) {
            null
        }
    }

    companion object {
        const val FILE_NAME = "the-quiet-engine.pdf"
        const val ASSET = "sample/$FILE_NAME"
    }
}
