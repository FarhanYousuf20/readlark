// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class SsimTest {
    private val w = 64
    private val h = 48

    /** A soft gradient with a few hard edges, like text on a screen. */
    private val image = DoubleArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val edge = if ((x / 8 + y / 8) % 2 == 0) 60 else 0
        (x * 3 + y * 2 + edge).toDouble().coerceAtMost(255.0)
    }

    @Test fun identicalImagesScoreOne() {
        assertEquals(1.0, Ssim.mean(image, image.copyOf(), w, h), 1e-9)
    }

    @Test fun scoreFallsAsTheImageChanges() {
        val rng = Random(1)
        val slight = DoubleArray(image.size) { (image[it] + rng.nextDouble(-4.0, 4.0)).coerceIn(0.0, 255.0) }
        val heavy = DoubleArray(image.size) { (image[it] + rng.nextDouble(-80.0, 80.0)).coerceIn(0.0, 255.0) }
        val inverted = DoubleArray(image.size) { 255.0 - image[it] }
        val s = Ssim.mean(image, slight, w, h)
        val hv = Ssim.mean(image, heavy, w, h)
        val inv = Ssim.mean(image, inverted, w, h)
        assertTrue(s > 0.9 && s < 1.0, "slight $s")
        assertTrue(hv < s, "heavy $hv")
        assertTrue(inv < 0.2, "inverted $inv")
    }

    @Test fun lumaWeightsGreenMost() {
        val l = Ssim.luma(intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt()))
        assertTrue(l[1] > l[0] && l[0] > l[2])
        assertEquals(255.0, l[3], 1e-9)
    }

    @Test fun rejectsDifferentSizes() {
        assertThrows<IllegalArgumentException> { Ssim.mean(image, DoubleArray(10), w, h) }
    }
}
