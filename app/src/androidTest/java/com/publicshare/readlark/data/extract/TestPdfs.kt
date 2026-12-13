// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import kotlin.random.Random

/** PDFs written on the device with Android's own PDF writer, so the tests carry no binary files. */
object TestPdfs {
    const val WIDTH = 612
    const val HEIGHT = 792
    const val LEFT = 72f
    const val FIRST_BASELINE = 100f
    const val STEP = 16f
    const val SIZE = 11f
    private const val HEADER_BASELINE = 40f
    private const val FOOTER_BASELINE = 760f
    private const val NOISE_W = 120
    private const val NOISE_H = 160
    private const val GREY_MIN = 40
    private const val GREY_MAX = 200

    fun bodyLine(page: Int, line: Int) = "Page ${page + 1}, line ${line + 1}: the river ran on past the town."

    /** [pages] text pages: a running head, [lines] body lines, a page number; page [blank] has nothing drawn. */
    fun text(file: File, pages: Int, lines: Int = 30, blank: Int = -1) = write(file, pages) { canvas, p ->
        if (p == blank) return@write
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = SIZE
            isAntiAlias = true
        }
        canvas.drawText("THE RIVER BOOK", LEFT, HEADER_BASELINE, paint)
        repeat(lines) { l -> canvas.drawText(bodyLine(p, l), LEFT, FIRST_BASELINE + l * STEP, paint) }
        canvas.drawText("${p + 1}", WIDTH / 2f, FOOTER_BASELINE, paint)
    }

    /** [pages] image-only pages, like a scanner's output (F01-AT05). */
    fun scan(file: File, pages: Int) {
        val random = Random(SEED)
        val noise = Bitmap.createBitmap(NOISE_W, NOISE_H, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until width) {
                for (y in 0 until height) {
                    val g = random.nextInt(GREY_MIN, GREY_MAX)
                    setPixel(x, y, Color.rgb(g, g, g))
                }
            }
        }
        val box = android.graphics.RectF(LEFT, LEFT, WIDTH - LEFT, HEIGHT - LEFT)
        write(file, pages) { canvas, _ -> canvas.drawBitmap(noise, null, box, null) }
        noise.recycle()
    }

    private fun write(file: File, pages: Int, draw: (Canvas, Int) -> Unit) {
        file.parentFile?.mkdirs()
        val doc = PdfDocument()
        try {
            repeat(pages) { p ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, p + 1).create())
                draw(page.canvas, p)
                doc.finishPage(page)
            }
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    private const val SEED = 7
}
