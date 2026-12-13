// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * F10-AT08 on a device, at the system font scale of 2.0: on ST3, ST4, ST5 (the list and one licence)
 * and the donation card, every control a TalkBack user can reach has a name, which is what TalkBack
 * reads. Layout and contrast at 200% are the Phase 3 goldens (font200 variants, with their
 * accessibility checks).
 */
@RunWith(AndroidJUnit4::class)
class F10AccessibilityE2eTest {
    private val device = Device()
    private var fontScaleBefore = "1.0"

    @Before fun fresh() {
        device.clearApp()
        val found = device.shell("settings get system font_scale").trim()
        fontScaleBefore = found.takeIf { it.toFloatOrNull() != null } ?: "1.0"
        device.shell("settings put system font_scale 2.0")
    }

    /** Puts back the font scale it found, so no later test runs at 200% by accident. */
    @After fun stop() {
        device.shell("settings put system font_scale $fontScaleBefore")
        device.forceStop()
    }

    @Test fun f10At08EveryControlIsNamedAtTwiceTheFontSize() {
        device.seedBooks(1)
        device.setListened(TEN_HOURS_S)
        device.launch()
        assertEquals("Library", device.waitForRoute("Library"))
        assertTrue("the card", device.within(WAIT_MS) { device.seesText("10 hours of listening") })
        allNamed("the donation card on the Library")
        device.tap("Settings")
        device.ui.findObject(By.pkg(APP).scrollable(true))?.scroll(androidx.test.uiautomator.Direction.DOWN, 1f)
        device.tap("Diagnostics")
        assertEquals("Diagnostics", device.waitForRoute("Diagnostics"))
        allNamed("ST3")
        device.ui.pressBack()
        device.ui.findObject(By.pkg(APP).scrollable(true))?.scroll(androidx.test.uiautomator.Direction.DOWN, 1f)
        device.tap("About Readlark")
        assertEquals("About", device.waitForRoute("About"))
        allNamed("ST4")
        device.ui.findObject(By.pkg(APP).scrollable(true))?.scroll(androidx.test.uiautomator.Direction.DOWN, 1f)
        device.tap("Licences")
        assertEquals("Licences", device.waitForRoute("Licences"))
        allNamed("ST5")
        device.tap(FIRST_LICENCE)
        assertEquals(FIRST_LICENCE, device.waitForRoute(FIRST_LICENCE))
        allNamed("ST5, one licence")
    }

    /** Every clickable element of the app on screen has text or a description (TalkBack's words for it). */
    private fun allNamed(where: String) {
        val nameless = device.ui.findObjects(By.pkg(APP).clickable(true)).filterNot(::named)
            .map { "${it.className} at ${it.visibleBounds}, ${it.childCount} children" }
        assertTrue("$where: unnamed controls $nameless", nameless.isEmpty())
    }

    /** A name on the element or anywhere inside it: TalkBack reads a control's merged content. */
    private fun named(node: androidx.test.uiautomator.UiObject2): Boolean =
        !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank() || node.children.any(::named)

    private companion object {
        const val TEN_HOURS_S = 36_000L
        const val WAIT_MS = 15_000L
        const val FIRST_LICENCE = "Activity"
    }
}
