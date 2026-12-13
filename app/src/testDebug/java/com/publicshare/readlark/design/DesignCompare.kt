// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.design

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File
import java.util.Locale

/**
 * Stage 1 of TEST_STRATEGY §4: puts an app render next to its design image, scores it with SSIM
 * and writes `<out>/<code>/<theme>-side-by-side.png` (design | app | difference, 8 dp grid on the
 * first two) and `<theme>.txt` with the score. `scripts/compare-to-design.sh` runs it.
 */
object DesignCompare {
    /** [A] TEST_STRATEGY §4: tune after the first three screens. */
    const val SSIM_THRESHOLD = 0.90

    /** 1 dp in the design images and the render (360 x 760 dp at 2x). */
    const val PX_PER_DP = 2
    const val WIDTH_PX = 360 * PX_PER_DP
    const val HEIGHT_PX = 760 * PX_PER_DP

    data class Result(val ssim: Double, val sideBySide: File, val score: File)

    /** `design/screens/<code>/<theme>.webp`, or a developer screen's reference in `scripts/design-compare/refs`. */
    fun reference(repo: File, code: String, theme: String): File {
        val design = File(repo, "design/screens/$code/$theme.webp")
        return if (design.isFile) design else File(repo, "scripts/design-compare/refs/$code/$theme.png")
    }

    fun run(code: String, theme: String, render: Bitmap, repo: File, out: File): Result {
        val refFile = reference(repo, code, theme)
        check(refFile.isFile) { "No design image for $code ($theme): $refFile" }
        val ref = checkNotNull(BitmapFactory.decodeFile(refFile.absolutePath)) { "Cannot decode $refFile" }
        check(ref.width == WIDTH_PX && ref.height == HEIGHT_PX) { "$refFile is ${ref.width}x${ref.height}" }
        check(render.width == WIDTH_PX && render.height == HEIGHT_PX) { "render is ${render.width}x${render.height}" }

        val a = pixels(ref)
        val b = pixels(render)
        val ssim = Ssim.mean(Ssim.luma(a), Ssim.luma(b), WIDTH_PX, HEIGHT_PX)

        val dir = File(out, code).apply { mkdirs() }
        val side = File(dir, "$theme-side-by-side.png")
        val score = File(dir, "$theme.txt")
        write(sideBySide(code, theme, ssim, ref, render, a, b), side)
        write(render, File(dir, "$theme-render.png"))
        score.writeText(String.format(Locale.ROOT, "%s %.4f\n", theme, ssim))
        return Result(ssim, side, score)
    }

    private fun pixels(bitmap: Bitmap): IntArray =
        IntArray(WIDTH_PX * HEIGHT_PX).also { bitmap.getPixels(it, 0, WIDTH_PX, 0, 0, WIDTH_PX, HEIGHT_PX) }

    @Suppress("LongParameterList")
    private fun sideBySide(
        code: String,
        theme: String,
        ssim: Double,
        ref: Bitmap,
        render: Bitmap,
        a: IntArray,
        b: IntArray,
    ): Bitmap {
        val width = WIDTH_PX * PANES + GAP * (PANES - 1)
        val out = Bitmap.createBitmap(width, HEADER + HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(BACKDROP)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = TEXT_SIZE }
        val verdict = if (ssim >= SSIM_THRESHOLD) "meets" else "below"
        val title = String.format(
            Locale.ROOT, "%s  %s  SSIM %.4f (%s %.2f)", code, theme, ssim, verdict, SSIM_THRESHOLD,
        )
        canvas.drawText(title, GAP.toFloat(), HEADER * TITLE_BASELINE, text)
        listOf("Design", "App", "Difference").forEachIndexed { i, label ->
            canvas.drawText(label, left(i) + GAP.toFloat(), HEADER - GAP / 2f, text)
        }
        canvas.drawBitmap(ref, left(0), HEADER.toFloat(), null)
        canvas.drawBitmap(render, left(1), HEADER.toFloat(), null)
        canvas.drawBitmap(difference(a, b), left(2), HEADER.toFloat(), null)
        grid(canvas, left(0))
        grid(canvas, left(1))
        return out
    }

    /** The design dimmed to grey, with every changed pixel in red by how much its luma moved. */
    private fun difference(a: IntArray, b: IntArray): Bitmap {
        val la = Ssim.luma(a)
        val lb = Ssim.luma(b)
        val px = IntArray(a.size) { i ->
            val delta = kotlin.math.abs(la[i] - lb[i]).toInt().coerceAtMost(CHANNEL_MAX)
            val grey = (la[i] * DIM).toInt()
            if (delta > DIFF_FLOOR) {
                Color.rgb(CHANNEL_MAX, CHANNEL_MAX - delta, CHANNEL_MAX - delta)
            } else {
                Color.rgb(grey, grey, grey)
            }
        }
        return Bitmap.createBitmap(px, WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888)
    }

    /** An 8 dp grid, with every 64 dp line stronger. */
    private fun grid(canvas: Canvas, left: Float) {
        val fine = Paint().apply { color = GRID; strokeWidth = 1f }
        val major = Paint().apply { color = GRID_MAJOR; strokeWidth = 1f }
        val step = GRID_DP * PX_PER_DP
        val top = HEADER.toFloat()
        val bottom = (HEADER + HEIGHT_PX).toFloat()
        for (x in 0..WIDTH_PX step step) {
            val paint = if (x % (step * MAJOR_EVERY) == 0) major else fine
            canvas.drawLine(left + x, top, left + x, bottom, paint)
        }
        for (y in 0..HEIGHT_PX step step) {
            val paint = if (y % (step * MAJOR_EVERY) == 0) major else fine
            canvas.drawLine(left, top + y, left + WIDTH_PX, top + y, paint)
        }
    }

    private fun left(pane: Int) = (pane * (WIDTH_PX + GAP)).toFloat()

    private fun write(bitmap: Bitmap, file: File) {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)) }
    }

    private const val PANES = 3
    private const val GAP = 24
    private const val HEADER = 120
    private const val TITLE_BASELINE = 0.38f
    private const val TEXT_SIZE = 30f
    private const val GRID_DP = 8
    private const val MAJOR_EVERY = 8
    private const val CHANNEL_MAX = 255
    private const val DIFF_FLOOR = 8
    private const val DIM = 0.6
    private const val PNG_QUALITY = 100
    private val BACKDROP = Color.rgb(0x30, 0x30, 0x30)
    private val GRID = Color.argb(0x30, 0xFF, 0x00, 0xFF)
    private val GRID_MAJOR = Color.argb(0x70, 0xFF, 0x00, 0xFF)
}
