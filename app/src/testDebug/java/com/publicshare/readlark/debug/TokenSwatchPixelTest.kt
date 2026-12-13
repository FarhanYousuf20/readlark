// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.DesignTokens
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * P1-03 Done when: the token swatch screen, rendered for real (Robolectric native graphics), shows
 * every colour from design/tokens/tokens.json. Expected values come from tokens.json, not the theme.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Tall window: all 31 swatches must be on screen to be drawn.
@Config(sdk = [36], qualifiers = "w360dp-h1600dp-xhdpi")
class TokenSwatchPixelTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun light() = check(dark = false)

    @Test fun dark() = check(dark = true)

    private fun check(dark: Boolean) {
        compose.setContent { AudioReaderTheme(darkTheme = dark) { ColorSwatches() } }
        val paper = pick(DesignTokens.colors.getValue("paper"), dark)
        compose.waitForIdle()
        val bitmap = drawComposeView()
        val wrong = DesignTokens.colors.mapNotNull { (name, pair) ->
            val token = pick(pair, dark)
            // Translucent tokens (scrim) are seen over the swatch's paper ground.
            val expected = over(token, paper)
            val b = compose.onNodeWithTag("swatch:$name").fetchSemanticsNode().boundsInRoot
            if (b.bottom > bitmap.height || b.right > bitmap.width) {
                return@mapNotNull "$name: swatch is off screen (${b.bottom.roundToInt()} px > ${bitmap.height} px)"
            }
            val got = bitmap.getPixel(b.center.x.roundToInt(), b.center.y.roundToInt())
            if (close(expected, got)) {
                null
            } else {
                "$name: tokens.json ${DesignTokens.hex(expected)}, screen ${DesignTokens.hex(got)}"
            }
        }
        assertEquals("theme ${if (dark) "dark" else "light"}", emptyList<String>(), wrong)
    }

    /** Draws the ComposeView with Robolectric's native canvas; node bounds are relative to it. */
    private fun drawComposeView(): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val content = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            val view: View = content.getChildAt(0)
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
        }
        return bitmap
    }

    private fun pick(p: Pair<Int, Int>, dark: Boolean) = if (dark) p.second else p.first

    private fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF

    private fun over(fg: Int, bg: Int): Int {
        val a = ch(fg, 24) / 255f
        fun mix(s: Int) = (ch(fg, s) * a + ch(bg, s) * (1 - a)).roundToInt()
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** ±1 per channel: rounding through float colour; anything more is a real difference. */
    private fun close(a: Int, b: Int) = listOf(16, 8, 0).all { abs(ch(a, it) - ch(b, it)) <= 1 }
}
