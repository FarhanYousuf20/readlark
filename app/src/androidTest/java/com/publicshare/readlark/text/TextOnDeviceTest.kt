// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F06-AT01 on a device (plan, 10 Dec 2026): `:text` runs its golden tests on the JVM, but the app runs
 * it on Android, whose regular expressions are ICU's and may read `\d`, `\w` or `\b` differently from
 * the JVM's. Every corpus case, including digits other than 0 to 9 (`paste-unicode-digits`), must give
 * the JVM's snapshot byte for byte here too.
 */
@RunWith(AndroidJUnit4::class)
class TextOnDeviceTest {
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    private fun snapshot(name: String) = assets.open("golden/$name.golden.txt").bufferedReader().use { it.readText() }

    @Test fun everyCaseMatchesItsJvmSnapshot() {
        val differ = GoldenRender.names.filter { GoldenRender.render(it) != snapshot(it) }
        assertEquals("cases whose output differs on this device from the JVM's snapshot", emptyList<String>(), differ)
    }

    @Test fun digitsOtherThanZeroToNineReadAsOnTheJvm() {
        assertEquals(snapshot("paste-unicode-digits"), GoldenRender.render("paste-unicode-digits"))
    }

    /** Records how this platform's regular expressions treat other scripts' digits and letters (logcat). */
    @Test fun recordsWhatTheCharacterClassesMatch() {
        val probes = linkedMapOf(
            "\\d ٣ (Arabic-Indic)" to Regex("\\d").matches("٣"),
            "\\d १ (Devanagari)" to Regex("\\d").matches("१"),
            "\\w é" to Regex("\\w").matches("é"),
            "\\b between a and é" to Regex("a\\bé").containsMatchIn("aé"),
            "\\s no-break space" to Regex("\\s").matches("\u00A0"),
        )
        probes.forEach { (what, matches) -> Log.i(TAG, "$what: $matches") }
    }

    private companion object {
        const val TAG = "TextOnDevice"
    }
}
