// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.extract.ExtractedPageStore
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.PositionDao
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.data.pages.PageImages
import com.publicshare.readlark.dev.DevOverrides
import com.publicshare.readlark.navigation.ReaderPageModel
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.nowplaying.PlayerConnection
import com.publicshare.readlark.text.PageText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What the page view reads (grouped, as the Reader's deps are). */
class ReaderPageDeps @Inject constructor(
    val library: LibraryDao,
    val positions: PositionDao,
    val pages: ExtractedPageStore,
    val storage: AppStorage,
    val overrides: DevOverrides,
)

/**
 * F07 page view (P4-10b): the book's pages drawn by androidx.pdf in its sandbox ([PageImages]),
 * their line boxes from the extraction (for the highlight and taps), and the page the view follows.
 */
@HiltViewModel
class ReaderPageViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val deps: ReaderPageDeps,
    player: PlayerConnection,
    @ApplicationContext context: Context,
) : ViewModel(), ReaderPageModel {
    private val docSha = saved.toRoute<Route.Reader>().docSha
    private val images = PageImages(context, deps.storage, deps.overrides, docSha)

    override val pageCount: StateFlow<Int> = deps.library.observeLibrary()
        .map { rows -> rows.firstOrNull { it.document.docSha == docSha }?.document }
        .map { doc -> if (doc == null || doc.sourceType == SourceType.PASTE) 0 else doc.pageCount }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    override val scanned: StateFlow<Set<Int>> = deps.pages.observeScannedPages(docSha)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    override val extracted: StateFlow<Int> = deps.pages.observeExtractedCount(docSha)
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    override val page: StateFlow<Int> = combine(player.state, deps.positions.observe(docSha)) { snapshot, position ->
        snapshot?.takeIf { it.docSha == docSha }?.page ?: position?.page ?: 0
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    override suspend fun image(index: Int, widthPx: Int): Bitmap? = images.render(index, widthPx)

    override suspend fun geometry(index: Int): PageText? =
        deps.pages.load(docSha, index..index).firstOrNull()?.takeIf { it.lines.isNotEmpty() }

    override fun onCleared() = images.close()
}
