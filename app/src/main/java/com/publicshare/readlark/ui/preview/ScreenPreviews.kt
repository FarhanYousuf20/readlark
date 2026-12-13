// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.preview

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/**
 * The seven shapes every screen is previewed in (P1-04). Sizes follow the emulator profiles in
 * docs/TEST_STRATEGY.md §10; font 2.0 is on the design-size phone (design/ACCESSIBILITY.md check 3).
 * [ScreenPreviewSpecs] lists the same shapes for tests, which render each one and check for
 * clipped text.
 */
@Preview(name = ScreenPreviewSpecs.SMALL, device = ScreenPreviewSpecs.SMALL_DEVICE, showBackground = true)
@Preview(name = ScreenPreviewSpecs.DESIGN, device = ScreenPreviewSpecs.DESIGN_DEVICE, showBackground = true)
@Preview(name = ScreenPreviewSpecs.LARGE, device = ScreenPreviewSpecs.LARGE_DEVICE, showBackground = true)
@Preview(name = ScreenPreviewSpecs.TABLET, device = ScreenPreviewSpecs.TABLET_DEVICE, showBackground = true)
@Preview(name = ScreenPreviewSpecs.FOLDABLE, device = ScreenPreviewSpecs.FOLDABLE_DEVICE, showBackground = true)
@Preview(
    name = ScreenPreviewSpecs.FONT_200,
    device = ScreenPreviewSpecs.DESIGN_DEVICE,
    fontScale = ScreenPreviewSpecs.LARGE_FONT_SCALE,
    showBackground = true,
)
@Preview(
    name = ScreenPreviewSpecs.DARK,
    device = ScreenPreviewSpecs.DESIGN_DEVICE,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
    showBackground = true,
)
annotation class ScreenPreviews

/** One preview shape, in a form tests can use. */
data class ScreenPreviewSpec(
    val name: String,
    val widthDp: Int,
    val heightDp: Int,
    val fontScale: Float = 1f,
    val dark: Boolean = false,
)

object ScreenPreviewSpecs {
    const val SMALL = "Small phone 320 dp"
    const val DESIGN = "Design size 360 x 760"
    const val LARGE = "Large phone 480 dp"
    const val TABLET = "Tablet landscape"
    const val FOLDABLE = "Foldable, unfolded"
    const val FONT_200 = "Font 200%"
    const val DARK = "Dark"

    const val SMALL_DEVICE = "spec:width=320dp,height=640dp"
    const val DESIGN_DEVICE = "spec:width=360dp,height=760dp"
    const val LARGE_DEVICE = "spec:width=480dp,height=1000dp"
    const val TABLET_DEVICE = "spec:width=1280dp,height=800dp,orientation=landscape"

    // Android Studio's reference foldable, unfolded. TEST_STRATEGY §10 names no size for E-fold.
    const val FOLDABLE_DEVICE = "spec:width=673dp,height=841dp"
    const val LARGE_FONT_SCALE = 2f

    val all: List<ScreenPreviewSpec> = listOf(
        ScreenPreviewSpec(SMALL, widthDp = 320, heightDp = 640),
        ScreenPreviewSpec(DESIGN, widthDp = 360, heightDp = 760),
        ScreenPreviewSpec(LARGE, widthDp = 480, heightDp = 1000),
        ScreenPreviewSpec(TABLET, widthDp = 1280, heightDp = 800),
        ScreenPreviewSpec(FOLDABLE, widthDp = 673, heightDp = 841),
        ScreenPreviewSpec(FONT_200, widthDp = 360, heightDp = 760, fontScale = LARGE_FONT_SCALE),
        ScreenPreviewSpec(DARK, widthDp = 360, heightDp = 760, dark = true),
    )
}
