// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.publicshare.readlark.R
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.ui.components.PageError
import com.publicshare.readlark.ui.components.pageHighlight
import com.publicshare.readlark.ui.theme.AppTheme

/**
 * F07 page view (RD1): the PDF's own pages, one at a time in the page frame, swiped through; each
 * drawn by androidx.pdf, never re-coloured, with the spoken sentence's `page-highlight` drawn on the
 * page itself, so it scales with zoom. Pinch zooms 1x to 4x and a double tap toggles 1x and 2x;
 * while zoomed, a drag pans the page instead of turning it. A page that cannot be drawn shows the
 * page error with Try again; the audio goes on (I11). Decorative to TalkBack: the Text view is the
 * accessible way through the book (§17).
 */
@Composable
fun ReaderPages(pager: PagerState, source: ReaderPagesSource, modifier: Modifier = Modifier) {
    HorizontalPager(pager, modifier.fillMaxSize(), beyondViewportPageCount = 1) { index ->
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
            val width = constraints.maxWidth
            var attempt by remember { mutableIntStateOf(0) }
            val failures = remember { mutableIntStateOf(0) }
            val image by produceState<PageLoad>(PageLoad.Loading, index, width, attempt) {
                val bitmap = source.image(index, width)
                if (bitmap == null) failures.intValue++
                value = bitmap?.let { PageLoad.Ready(it) } ?: PageLoad.Failed
            }
            val geometry by produceState<PageText?>(null, index, source.extracted) {
                if (value == null) value = source.geometry(index) // extracted after it was first asked
            }
            when (val shown = image) {
                PageLoad.Loading -> Unit
                PageLoad.Failed -> PageError(
                    stringResource(
                        if (failures.intValue >= PAGE_FAILURES_SUGGEST_TEXT) {
                            R.string.page_error_repeated // RD1-error: three in a row suggests Text view
                        } else {
                            R.string.page_error
                        },
                    ),
                    stringResource(R.string.action_try_again),
                    { attempt++ },
                )
                is PageLoad.Ready -> ZoomablePage(shown.bitmap, geometry, source)
            }
        }
    }
}

private sealed interface PageLoad {
    data object Loading : PageLoad

    data object Failed : PageLoad

    data class Ready(val bitmap: Bitmap) : PageLoad
}

@Composable
private fun ZoomablePage(bitmap: Bitmap, geometry: PageText?, source: ReaderPagesSource) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    // The page's own laid-out size: narrower than the screen when its height is the limit (landscape,
    // tablets), so taps are measured against the page, not the screen (audit UI-13).
    var pageSize by remember { mutableStateOf(IntSize.Zero) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
        offset = if (scale > MIN_ZOOM) clamp(offset + pan, scale, pageSize) else Offset.Zero
    }
    // The tap handler outlives recompositions: it reads the latest source and page (audit UI-13).
    val latestSource by rememberUpdatedState(source)
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val color = AppTheme.extended.pageHighlight
    Box(
        Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .pointerInput(geometry) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > MIN_ZOOM) MIN_ZOOM else DOUBLE_TAP_ZOOM
                        offset = Offset.Zero
                    },
                    onTap = { at ->
                        val page = geometry ?: return@detectTapGestures
                        val w = pageSize.width.toFloat()
                        val h = pageSize.height.toFloat()
                        if (w <= 0f || h <= 0f) return@detectTapGestures
                        // Undo the layout (centred at the top), the move and the zoom about the page's centre.
                        val left = (size.width - w) / 2f
                        val x = w / 2f + (at.x - left - offset.x - w / 2f) / scale
                        val y = h / 2f + (at.y - offset.y - h / 2f) / scale
                        latestSource.onTap(page, x / w, y / h)
                    },
                )
            }
            .transformable(transform, canPan = { scale > MIN_ZOOM }),
        contentAlignment = Alignment.TopCenter,
    ) {
        Image(
            image,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(bitmap.width / bitmap.height.toFloat())
                .onSizeChanged { pageSize = it }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .pageHighlight(color) { geometry?.let(source.highlight).orEmpty() },
        )
    }
}

/** Panning stops at the zoomed page's edges: it never moves off the screen into blank space (audit UI-13). */
private fun clamp(offset: Offset, scale: Float, page: IntSize): Offset {
    val maxX = (scale - 1f) * page.width / 2f
    val maxY = (scale - 1f) * page.height / 2f
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 4f
private const val DOUBLE_TAP_ZOOM = 2f
