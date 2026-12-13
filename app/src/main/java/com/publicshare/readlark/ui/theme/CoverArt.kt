// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.publicshare.readlark.R
import java.io.ByteArrayOutputStream

/**
 * The letter cover as an image for Android's media surfaces (SY1 to SY3: "artwork (letter cover)"):
 * the coral cover with the title's first letter in Manrope 800, as the mockups draw it. Media
 * surfaces take their colours from the artwork, so the light theme's cover colours are used.
 */
object CoverArt {
    private const val SIZE = 256
    private const val CORNER = 40f
    private const val LETTER = 0.5f
    private const val QUALITY = 100

    fun png(context: Context, title: String): ByteArray {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LightExtended.cover2.toArgb() }
        canvas.drawRoundRect(RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat()), CORNER, CORNER, ground)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LightExtended.onCoral.toArgb()
            textSize = SIZE * LETTER
            textAlign = Paint.Align.CENTER
            typeface = ResourcesCompat.getFont(context, R.font.manrope_800)
        }
        val letter = (title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '?').toString()
        val y = SIZE / 2f - (ink.descent() + ink.ascent()) / 2f
        canvas.drawText(letter, SIZE / 2f, y, ink)
        return ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, QUALITY, it)
            bitmap.recycle()
            it.toByteArray()
        }
    }
}
