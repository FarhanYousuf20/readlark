// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

/**
 * Structural similarity (Wang et al. 2004) on luma, with a square uniform window and sample
 * covariance (the scikit-image defaults: 7 x 7, K1 0.01, K2 0.03). Returns the mean over every window.
 */
object Ssim {
    private const val K1 = 0.01
    private const val K2 = 0.03
    private const val RANGE = 255.0
    private const val C1 = K1 * RANGE * K1 * RANGE
    private const val C2 = K2 * RANGE * K2 * RANGE
    const val WINDOW = 7

    /** Rec. 601 luma of opaque ARGB pixels. */
    fun luma(argb: IntArray): DoubleArray = DoubleArray(argb.size) { i ->
        val p = argb[i]
        0.299 * (p shr 16 and 0xFF) + 0.587 * (p shr 8 and 0xFF) + 0.114 * (p and 0xFF)
    }

    fun mean(x: DoubleArray, y: DoubleArray, width: Int, height: Int, window: Int = WINDOW): Double {
        require(x.size == width * height && y.size == x.size) { "images must be the same size" }
        require(width >= window && height >= window) { "image smaller than the window" }
        val sx = Integral(width, height) { x[it] }
        val sy = Integral(width, height) { y[it] }
        val sxx = Integral(width, height) { x[it] * x[it] }
        val syy = Integral(width, height) { y[it] * y[it] }
        val sxy = Integral(width, height) { x[it] * y[it] }
        val n = (window * window).toDouble()
        val cov = n / (n - 1)
        var total = 0.0
        var count = 0
        for (top in 0..height - window) {
            for (left in 0..width - window) {
                val mx = sx.sum(left, top, window) / n
                val my = sy.sum(left, top, window) / n
                val vx = (sxx.sum(left, top, window) / n - mx * mx) * cov
                val vy = (syy.sum(left, top, window) / n - my * my) * cov
                val vxy = (sxy.sum(left, top, window) / n - mx * my) * cov
                total += ((2 * mx * my + C1) * (2 * vxy + C2)) / ((mx * mx + my * my + C1) * (vx + vy + C2))
                count++
            }
        }
        return total / count
    }

    /** Summed-area table, one row and column larger than the image. */
    private class Integral(private val width: Int, height: Int, value: (Int) -> Double) {
        private val stride = width + 1
        private val table = DoubleArray(stride * (height + 1))

        init {
            for (row in 0 until height) {
                var rowSum = 0.0
                for (col in 0 until width) {
                    rowSum += value(row * width + col)
                    table[(row + 1) * stride + col + 1] = table[row * stride + col + 1] + rowSum
                }
            }
        }

        fun sum(left: Int, top: Int, size: Int): Double {
            val a = top * stride + left
            val b = (top + size) * stride + left
            return table[b + size] - table[a + size] - table[b] + table[a]
        }
    }
}
