// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.pow

/**
 * F07 page view checks from a screenshot (the page is hidden from TalkBack, so from UiAutomator too):
 * the paper is the commonest colour in the page area, the highlight the commonest reddish one.
 */
data class PagePixels(val paper: Int, val highlight: Int?) {
    /** WCAG contrast of the highlight fill to the paper (F07-AT10 wants at least 1.3). */
    val contrast: Double get() = highlight?.let { ratio(luminance(paper), luminance(it)) } ?: 0.0

    /** The paper's relative luminance: an inverted page would be dark. */
    val paperLuminance: Double get() = luminance(paper)

    companion object {
        fun of(screen: Bitmap): PagePixels {
            val counts = HashMap<Int, Int>()
            // The page area: below the top bar, above the player card, inside the side margins.
            for (y in (screen.height * TOP).toInt() until (screen.height * BOTTOM).toInt() step STEP) {
                for (x in (screen.width * SIDE).toInt() until (screen.width * (1 - SIDE)).toInt() step STEP) {
                    val c = screen.getPixel(x, y) or OPAQUE
                    counts[c] = (counts[c] ?: 0) + 1
                }
            }
            val paper = counts.maxBy { it.value }.key
            val highlight = counts.filter { (c, n) -> c != paper && n >= MIN_PIXELS && reddish(c) }
                .maxByOrNull { it.value }?.key
            return PagePixels(paper, highlight)
        }

        private fun reddish(c: Int) = Color.red(c) - Color.blue(c) >= RED_MARGIN && Color.red(c) >= MIN_RED

        private fun luminance(c: Int): Double {
            fun ch(v: Int): Double = (v / MAX).let { if (it <= LOW) it / LOW_DIV else ((it + A) / (1 + A)).pow(GAMMA) }
            return R_W * ch(Color.red(c)) + G_W * ch(Color.green(c)) + B_W * ch(Color.blue(c))
        }

        private fun ratio(a: Double, b: Double) = (maxOf(a, b) + FLARE) / (minOf(a, b) + FLARE)

        private const val TOP = 0.15
        private const val BOTTOM = 0.70
        private const val SIDE = 0.12
        private const val STEP = 3
        private const val OPAQUE = 0xFF shl 24
        private const val MIN_PIXELS = 40
        private const val RED_MARGIN = 25
        private const val MIN_RED = 150
        private const val MAX = 255.0
        private const val LOW = 0.03928
        private const val LOW_DIV = 12.92
        private const val A = 0.055
        private const val GAMMA = 2.4
        private const val R_W = 0.2126
        private const val G_W = 0.7152
        private const val B_W = 0.0722
        private const val FLARE = 0.05
    }
}
