// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.debug.menu.findScreen
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the screen named by `-Preadlark.compareCode` (default: the token swatch) at the design
 * size, 360 x 760 dp at 2x, and compares it with its design image. Run it through
 * `scripts/compare-to-design.sh <code>`, which prints the scores and the image paths.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h760dp-xhdpi")
class DesignCompareTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val code = System.getProperty("readlark.compareCode") ?: "dev-tokens"
    private val repo = File(System.getProperty("readlark.repoRoot"))
    private val out = File(System.getProperty("readlark.compareOut"))

    @Test fun light() = compare(dark = false)

    @Test fun dark() = compare(dark = true)

    private fun compare(dark: Boolean) {
        val screen = checkNotNull(findScreen(code)) { "Unknown screen code $code" }
        val content = checkNotNull(screen.content) { "$code is not built yet (${screen.note})" }
        compose.mainClock.autoAdvance = false // freeze animations, as the goldens do
        compose.setContent {
            AudioReaderTheme(darkTheme = dark) {
                Box(Modifier.size(DESIGN_WIDTH, DESIGN_HEIGHT).testTag(TAG)) { content() }
            }
        }
        compose.activity.fakeSystemBars()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        val render = drawNode()
        val result = DesignCompare.run(code, if (dark) "dark" else "light", render, repo, out)
        assertTrue(result.sideBySide.isFile)
        assertTrue(result.ssim in -1.0..1.0)
    }

    /**
     * Draws the tagged node in software. `captureToImage` waits for a real frame, which never
     * comes while the test clock is paused.
     */
    private fun drawNode(): Bitmap {
        val bounds = compose.onNodeWithTag(TAG).fetchSemanticsNode().boundsInWindow
        val root = compose.activity.findViewById<ViewGroup>(android.R.id.content)
        val bitmap = Bitmap.createBitmap(bounds.width.toInt(), bounds.height.toInt(), Bitmap.Config.ARGB_8888)
        val origin = IntArray(2).also(root::getLocationInWindow)
        compose.runOnUiThread {
            Canvas(bitmap).apply {
                translate(origin[0] - bounds.left, origin[1] - bounds.top)
                root.draw(this)
            }
        }
        return bitmap
    }

    private companion object {
        const val TAG = "design-compare"
        val DESIGN_WIDTH = 360.dp
        val DESIGN_HEIGHT = 760.dp
    }
}
