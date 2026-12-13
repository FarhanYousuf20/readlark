// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadActions
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadScreen
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoicesActions
import com.publicshare.readlark.ui.screens.voices.VoicesScreen
import com.publicshare.readlark.voice.Voice

/** VO1 on the real voices (P5-05): Download and a natural voice's Test again open VO2/VO3 for it. */
internal fun NavGraphBuilder.voicesDestination(nav: Navigator) {
    composable<Route.Voices> {
        val model = LocalScreenModels.current.voices()
        val state by model.state.collectAsState()
        val c = nav.controller
        OnReturn(model::refresh)
        VoicesScreen(
            state,
            VoicesActions(
                onBack = { c.popBackStack() },
                onSelect = model::onSelect,
                onDownload = { c.navigate(Route.VoiceDownload(Voice.of(it).id)) },
                onTryAgain = model::onTryAgain,
                onTestAgain = {
                    val kind = model.onTestAgain()
                    if (kind != VoiceKind.Phone) c.navigate(Route.VoiceDownload(Voice.of(kind).id))
                },
            ),
        )
    }
}

/** VO2 then VO3 for one voice (P5-05): the real download, the benchmark, the result and its choice. */
internal fun NavGraphBuilder.voiceDownloadDestination(nav: Navigator) {
    composable<Route.VoiceDownload> {
        val model = LocalScreenModels.current.voiceDownload()
        val state by model.state.collectAsState()
        val activity = LocalActivity.current
        LaunchedEffect(model) { model.confirm.collect { activity?.let(model::onConfirm) } }
        OnReturn(model::onReturn)
        val c = nav.controller
        val close = { c.popBackStack(); Unit }
        VoiceDownloadScreen(
            state,
            VoiceDownloadActions(
                onBack = close,
                onCancel = { model.onCancel(); close() },
                onMobileData = model::onMobileData,
                onOpenStorage = { c.navigate(Route.Storage) },
                onNotNow = close,
                onRetry = model::onRetry,
                onDetails = { c.navigate(Route.Diagnostics) },
                onMakeDefault = { model.onMakeDefault(); close() },
                onKeepCurrent = { model.onKeepCurrent(); close() },
            ),
        )
    }
}

/** Runs [action] each time the screen comes back (from another screen or the background). */
@Composable
private fun OnReturn(action: () -> Unit) {
    LifecycleResumeEffect(action) {
        action()
        onPauseOrDispose { }
    }
}
