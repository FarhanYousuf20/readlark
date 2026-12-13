// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.os.Build
import android.os.Trace

/**
 * F03-AT02's trace markers (TEST_STRATEGY §9, P6-01d): an async section opens when the UI sends a
 * control and closes when the player has applied it (play or pause set, the playlist on the target
 * sentence), so a system trace times each control from tap to effect. Audio starting is NFR-PERF-03's
 * timer, not this one. Names and fixed cookies only; no book data. Android 10+ (the trace API).
 */
object ControlTrace {
    enum class Control {
        PLAY, PAUSE, FORWARD, BACK;

        /** The async section's cookie: one fixed number per control. */
        val cookie: Int get() = ordinal + 1
    }

    /** The section's name: `control:PLAY`, `control:PAUSE`, `control:FORWARD`, `control:BACK`. */
    fun section(control: Control): String = "control:${control.name}"

    fun begin(control: Control) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Trace.beginAsyncSection(section(control), control.cookie)
    }

    /** Closes [control]'s section; harmless when none is open (a headset's command, say). */
    fun end(control: Control) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Trace.endAsyncSection(section(control), control.cookie)
    }
}
