// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** What another app handed us through Share or Open with (SY4). Untrusted input (A5 surface 1). */
sealed interface IncomingShare {
    /** A file to import; whether it really is a PDF is decided from its bytes, not its MIME type. */
    data class File(val uri: Uri) : IncomingShare

    /** Shared text for the Paste screen. */
    data class Text(val text: String) : IncomingShare

    /** Something we cannot read at all, such as a `file://` path (E-IMP-01). */
    data object Unsupported : IncomingShare

    companion object {
        /**
         * Null when the intent carries nothing for us (the app then simply opens). Extras that cannot be
         * read (a sender's own Parcelable, which Android 9 to 12 unpack with the rest) are Unsupported,
         * not a crash of the share target (crash and ANR audit, 9 Dec 2026).
         */
        @Suppress("SwallowedException", "TooGenericExceptionCaught") // the sender's data, not ours
        fun from(intent: Intent): IncomingShare? = try {
            read(intent)
        } catch (e: RuntimeException) {
            Unsupported
        }

        private fun read(intent: Intent): IncomingShare? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let(::file)
            // Text first: a `text/plain` share opens Paste even if it also carries a stream.
            Intent.ACTION_SEND -> text(intent)
                ?: IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let(::file)
                // Audit DS-23: some apps put the file only in the clip data; its read grant covers it too.
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri?.let(::file)
            else -> null
        }

        private fun file(uri: Uri): IncomingShare =
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) File(uri) else Unsupported

        private fun text(intent: Intent): IncomingShare? {
            if (intent.type?.startsWith("text/") != true) return null
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            return text?.takeIf { it.isNotBlank() }?.let(::Text)
        }
    }
}
