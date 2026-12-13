// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * F10 links: opened in the phone's browser with `ACTION_VIEW`, never in a web view, and only on a
 * listener's tap. The app makes no request itself. With no browser, the snackbar says so.
 */
class LinkOpener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val events: AppEvents,
) {
    @Suppress("SwallowedException") // no browser is the answer itself: the snackbar says so (F10)
    fun open(url: String) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(view)
        } catch (e: ActivityNotFoundException) {
            events.send(AppEvent.Snackbar(R.string.error_no_browser))
        }
    }
}
