// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.publicshare.readlark.importing.IncomingInbox
import com.publicshare.readlark.importing.IncomingShare
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The share target (SY4; A5 surface 3): receives Share and Open with, hands the request to
 * MainActivity through [IncomingInbox], and finishes without drawing. For a file it passes the
 * read grant on with the forwarding intent, so the grant lives as long as the app's own task.
 */
@AndroidEntryPoint
class ShareTargetActivity : ComponentActivity() {
    @Inject lateinit var inbox: IncomingInbox

    @Suppress("SwallowedException") // an ungranted file is forwarded without it; the import reports E-IMP-03
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val share = IncomingShare.from(intent)?.let(::refuseOwnFiles)
        val forward = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (share != null) inbox.post(share)
        if (share is IncomingShare.File) {
            forward.setData(share.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(forward)
        } catch (e: SecurityException) {
            // A sender that never granted us the file: forward without it; the import then fails as
            // E-IMP-03 instead of the share crashing (audit UI-02).
            forward.setData(null).removeFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(forward)
        }
        finish()
    }

    /**
     * A URI served by one of our own providers would make us copy our own private file into the
     * library on another app's say-so (confused deputy, A5 T-06). Treated as not a PDF.
     */
    private fun refuseOwnFiles(share: IncomingShare): IncomingShare {
        // "0@authority" names the same provider for user 0, and the lookup does not strip it (DS-15).
        val authority = (share as? IncomingShare.File)?.uri?.authority?.substringAfterLast('@') ?: return share
        val owner = packageManager.resolveContentProvider(authority, 0)?.packageName
        return if (owner == packageName) IncomingShare.Unsupported else share
    }
}
