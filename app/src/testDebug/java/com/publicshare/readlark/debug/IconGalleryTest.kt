// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.roundToInt

/**
 * P1-05 Done when: the icon gallery shows every icon named in DESIGN_SYSTEM.md (IconSetTest ties
 * AppIcon to that list). Each icon must be on screen, labelled, and actually draw a glyph.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1100dp-xhdpi")
class IconGalleryTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun light() = check(dark = false)

    @Test fun dark() = check(dark = true)

    private fun check(dark: Boolean) {
        compose.setContent { AudioReaderTheme(darkTheme = dark) { IconGalleryScreen() } }
        compose.waitForIdle()
        val bitmap = draw(if (dark) "dark" else "light")
        val problems = AppIcon.entries.mapNotNull { icon ->
            compose.onNodeWithText(galleryLabel(icon)).fetchSemanticsNode()
            val b = compose.onNodeWithTag("icon:${icon.name}").fetchSemanticsNode().boundsInRoot
            if (b.bottom > bitmap.height) return@mapNotNull "${icon.symbol}: off screen"
            val ground = bitmap.getPixel(b.left.roundToInt() - 2, b.top.roundToInt() - 2)
            var ink = 0
            for (x in b.left.roundToInt() until b.right.roundToInt()) {
                for (y in b.top.roundToInt() until b.bottom.roundToInt()) if (bitmap.getPixel(x, y) != ground) ink++
            }
            val share = ink.toFloat() / (b.width * b.height)
            if (share < MIN_INK) "${icon.symbol}: draws almost nothing (${"%.3f".format(share)} of its box)" else null
        }
        assertEquals(emptyList<String>(), problems)
    }

    private fun draw(name: String): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
        }
        val dir = File("build/outputs/screen-previews").apply { mkdirs() }
        File(dir, "icon-gallery_$name.png").outputStream()
            .use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        return bitmap
    }

    private companion object {
        /** A glyph covers far more than 3% of its 24 dp box; an empty or broken vector covers ~0. */
        const val MIN_INK = 0.03f
        const val PNG_QUALITY = 100
    }
}
