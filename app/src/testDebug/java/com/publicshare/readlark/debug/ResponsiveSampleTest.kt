// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.ui.preview.ScreenPreviewSpec
import com.publicshare.readlark.ui.preview.ScreenPreviewSpecs
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Dimens
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * P1-04 Done when: the sample screen renders in all seven @ScreenPreviews shapes with no clipped text.
 * Each shape is drawn at its own size and font scale; every text node must lay out without overflow
 * and be drawn whole (not cut by a parent). The renders are saved to
 * app/build/outputs/screen-previews/ for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The window is larger than every shape (tablet 1280 dp wide); each shape is drawn at its own size.
@Config(sdk = [36], qualifiers = "w1300dp-h1100dp-mdpi")
class ResponsiveSampleTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `seven shapes, matching the preview annotation`() = assertEquals(7, ScreenPreviewSpecs.all.size)

    @Test fun small() = check(ScreenPreviewSpecs.SMALL)

    @Test fun design() = check(ScreenPreviewSpecs.DESIGN)

    @Test fun large() = check(ScreenPreviewSpecs.LARGE)

    @Test fun tablet() = check(ScreenPreviewSpecs.TABLET)

    @Test fun foldable() = check(ScreenPreviewSpecs.FOLDABLE)

    @Test fun font200() = check(ScreenPreviewSpecs.FONT_200)

    @Test fun dark() = check(ScreenPreviewSpecs.DARK)

    private fun check(name: String) {
        val spec = ScreenPreviewSpecs.all.single { it.name == name }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, spec.fontScale)) {
                AudioReaderTheme(darkTheme = spec.dark) {
                    ResponsiveSampleScreen(Modifier.requiredSize(spec.widthDp.dp, spec.heightDp.dp))
                }
            }
        }
        compose.waitForIdle()
        saveRender(spec)
        assertContentColumn(spec)

        val problems = textNodes().flatMap { node ->
            val byId = SemanticsMatcher("id ${node.id}") { it.id == node.id }
            compose.onNode(byId, useUnmergedTree = true).performScrollTo()
            compose.waitForIdle()
            clipping(textNodes().single { it.id == node.id })
        }
        assertEquals("clipped text in \"${spec.name}\"", emptyList<String>(), problems)
    }

    private fun textNodes(): List<SemanticsNode> =
        compose.onAllNodesWithText().fetchSemanticsNodes()

    private fun clipping(node: SemanticsNode): List<String> {
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString().orEmpty().take(TEXT_PREVIEW)
        val layouts = mutableListOf<TextLayoutResult>()
        val laidOut = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true
        val out = mutableListOf<String>()
        if (!laidOut) out += "\"$text\": no text layout to check"
        layouts.forEach { layout -> out += overflow(text, layout) }
        // Only the scroll viewport may hide part of a node (it scrolls); any other clip cuts text off.
        val viewport = compose.onNodeWithTag(SCROLL_TAG).fetchSemanticsNode().boundsInRoot
        val visible = Rect(node.positionInRoot, node.size.toSize()).intersect(viewport)
        val drawn = node.boundsInRoot
        if (!close(drawn, visible)) out += "\"$text\": drawn $drawn, should be $visible"
        return out
    }

    /**
     * Text cut short: lines dropped by maxLines, an ellipsis, taller than its box, or a line wider
     * than its box. (didOverflowWidth is not used: the semantics layout is measured at the full
     * constraint width, so it reports overflow for short text that fits.)
     */
    private fun overflow(text: String, layout: TextLayoutResult): List<String> = buildList {
        if (layout.multiParagraph.didExceedMaxLines) add("\"$text\": more lines than maxLines allows")
        if (layout.didOverflowHeight) add("\"$text\": taller than its box")
        for (line in 0 until layout.lineCount) {
            if (layout.isLineEllipsized(line)) add("\"$text\": line ${line + 1} ends in an ellipsis")
            if (layout.getLineRight(line) > layout.size.width + 1) add("\"$text\": line ${line + 1} wider than its box")
        }
    }

    private fun close(a: Rect, b: Rect) = listOf(a.left - b.left, a.top - b.top, a.right - b.right, a.bottom - b.bottom)
        .all { abs(it) <= 1f }

    /** Full width on phones; 600 dp and centred on wide shapes. */
    private fun assertContentColumn(spec: ScreenPreviewSpec) {
        val node = compose.onNodeWithTag(CONTENT_TAG).fetchSemanticsNode()
        val density = compose.density.density
        val expectedWidth = minOf(spec.widthDp.toFloat(), Dimens.contentMax.value)
        assertEquals("${spec.name} column width", expectedWidth, node.size.width / density, 1f)
        val left = node.positionInRoot.x / density
        assertEquals("${spec.name} column centred", (spec.widthDp - expectedWidth) / 2, left, 1f)
    }

    private fun saveRender(spec: ScreenPreviewSpec) {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            val density = compose.density.density
            bitmap = Bitmap.createBitmap(
                (spec.widthDp * density).toInt(),
                (spec.heightDp * density).toInt(),
                Bitmap.Config.ARGB_8888,
            )
            view.draw(Canvas(bitmap))
        }
        val dir = File("build/outputs/screen-previews").apply { mkdirs() }
        File(dir, "responsive-sample_${spec.name.replace(Regex("[^A-Za-z0-9]+"), "-")}.png").outputStream()
            .use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithText() =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)

    private companion object {
        const val TEXT_PREVIEW = 40
        const val PNG_QUALITY = 100
    }
}
