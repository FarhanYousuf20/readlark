// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import java.util.concurrent.ConcurrentHashMap

/**
 * The error codes already shown as a snackbar since the app process started (SH3: "Each code at
 * most once per session"). A session is the process: a new one starts after the app is killed.
 */
object SessionNotices {
    private val shown = ConcurrentHashMap.newKeySet<String>()

    /** True the first time [code] is asked about in this process, false after. */
    fun firstTime(code: String): Boolean = shown.add(code)

    internal fun resetForTest() = shown.clear()
}
