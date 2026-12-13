// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import java.io.ByteArrayOutputStream

/**
 * A PDF of [pages] pages where the ones in [scans] are image-only, like a scanner's output (no text
 * layer, so F01 marks them scanned), and the rest carry a few lines of real text. Every page in
 * [scans] gives a scan-only book (E-IMP-04); some give scan pages inside a readable book (RD1-scan).
 */
fun scanPdf(context: Context, pages: Int, scans: Set<Int>): ByteArray {
    PDFBoxResourceLoader.init(context)
    val out = ByteArrayOutputStream()
    PDDocument().use { doc ->
        val scanImage = LosslessFactory.createFromImage(doc, scannedPaper())
        repeat(pages) { index ->
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { content ->
                if (index in scans) {
                    val box = page.mediaBox
                    content.drawImage(scanImage, MARGIN, MARGIN, box.width - 2 * MARGIN, box.height - 2 * MARGIN)
                } else {
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, FONT)
                    content.newLineAtOffset(MARGIN, TOP)
                    repeat(LINES) { line ->
                        content.showText("Page ${index + 1} has words on line ${line + 1}, and they can be read aloud.")
                        content.newLineAtOffset(0f, -LEADING)
                    }
                    content.endText()
                }
            }
        }
        doc.save(out)
    }
    return out.toByteArray()
}

/** Grey paper with dark ruled strokes: ink a scan check sees, but no text. */
private fun scannedPaper(): Bitmap {
    val bitmap = Bitmap.createBitmap(IMAGE_W, IMAGE_H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.rgb(PAPER, PAPER, PAPER_BLUE))
    val ink = Paint().apply {
        color = Color.DKGRAY
        strokeWidth = STROKE
    }
    var y = RULE_GAP
    while (y < IMAGE_H) {
        canvas.drawLine(IMAGE_W * RULE_INSET, y, IMAGE_W * (1 - RULE_INSET), y, ink)
        y += RULE_GAP
    }
    return bitmap
}

private const val MARGIN = 72f
private const val TOP = 700f
private const val FONT = 12f
private const val LEADING = 16f
private const val LINES = 12
private const val IMAGE_W = 300
private const val IMAGE_H = 400
private const val PAPER = 232
private const val PAPER_BLUE = 224
private const val STROKE = 6f
private const val RULE_GAP = 24f
private const val RULE_INSET = 0.1f
