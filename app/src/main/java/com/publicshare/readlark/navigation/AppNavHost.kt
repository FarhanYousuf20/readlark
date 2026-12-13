// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.publicshare.readlark.nowplaying.NowPlaying
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.publicshare.readlark.R

/**
 * The app's one stack (U1 navigation model, A1 ADR 05). Library and Paste run on real data
 * (P4-04); the rest stay placeholders until their Phase 4 task. [startSheet] opens on the start
 * screen (the debug menu uses it). [sendEvent] queues a snackbar or dialog for [events].
 */
@Composable
fun AppNavHost(
    startRoute: Route,
    modifier: Modifier = Modifier,
    startSheet: SheetRoute? = null,
    navController: NavHostController = rememberNavController(),
    events: Flow<AppEvent> = emptyFlow(),
    nowPlaying: NowPlaying? = null,
    onPlayPause: () -> Unit = {},
    sendEvent: (AppEvent) -> Unit = {},
) {
    val nav = Navigator(navController, startRoute, startSheet)
    EventHost(events, navController) {
    CompositionLocalProvider(LocalNowPlaying provides NowPlayingUi(nowPlaying, onPlayPause)) {
    // Tags read as resource ids by the e2e tests (the screen title, sheets).
    val tagged = modifier.semantics { testTagsAsResourceId = true }
    NavHost(navController, startDestination = startRoute, modifier = tagged) {
        welcomeDestination(nav)
        libraryDestination(navController, startSheet.takeIf { startRoute is Route.Library }, sendEvent)
        pasteDestination(navController, sendEvent)
        readerDestination(nav)
        voicesDestination(nav)
        voiceDownloadDestination(nav)
        settingsDestination(nav)
        storageDestination(nav)
        diagnosticsDestination(nav)
        aboutDestination(nav)
        licencesDestination(nav)
    }
    }
    }
}

/** The screen title, also the label of the button that opens it on a placeholder. */
@StringRes
fun Route.title(): Int = when (this) {
    Route.Onboarding -> R.string.route_onboarding
    Route.Library -> R.string.route_library
    Route.Paste -> R.string.route_paste
    is Route.Reader -> R.string.route_reader
    Route.Voices -> R.string.route_voices
    is Route.VoiceDownload -> R.string.download_title
    Route.Settings -> R.string.route_settings
    Route.Storage -> R.string.route_storage
    Route.Diagnostics -> R.string.route_diagnostics
    Route.About -> R.string.route_about
    Route.Licences -> R.string.route_licences
}

internal class Navigator(val controller: NavHostController, val startRoute: Route, val startSheet: SheetRoute?) {
    fun link(route: Route) = PlaceholderLink(route.title()) { controller.navigate(route) }
}
