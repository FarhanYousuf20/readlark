// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** The mockups' system bars, drawn empty (ar.css `.inset-top` 24 px, `.inset-bottom` 16 px). */
const val STATUS_BAR_DP = 24
const val NAVIGATION_BAR_DP = 16

/**
 * Gives the test window the mockups' status and navigation bars, so screens pad for them exactly
 * as on a phone (Robolectric's window has none). Call after `setContent`.
 */
fun ComponentActivity.fakeSystemBars() {
    val density = resources.displayMetrics.density
    val insets = WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (STATUS_BAR_DP * density).toInt(), 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (NAVIGATION_BAR_DP * density).toInt()))
        .build()
    val content = findViewById<ViewGroup>(android.R.id.content)
    runOnUiThread { ViewCompat.dispatchApplyWindowInsets(content.getChildAt(0), insets) }
}
