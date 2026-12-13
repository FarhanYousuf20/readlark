// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import com.publicshare.readlark.text.PageText

/** What the page view needs for one book: its pages, their line boxes, the highlight and taps. */
class ReaderPagesSource(
    val image: suspend (page: Int, widthPx: Int) -> Bitmap?,
    val geometry: suspend (page: Int) -> PageText?,
    /** Changes as pages are extracted, so a page with no line boxes yet asks again. */
    val extracted: Int,
    /** The current sentence's boxes on [PageText] (fractions of the page). */
    val highlight: (PageText) -> List<Rect>,
    /** A tap at ([Float], [Float]), fractions of the page: read from the sentence there (F07). */
    val onTap: (PageText, Float, Float) -> Unit,
)
