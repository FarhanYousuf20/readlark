// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.publicshare.readlark.ui.screens.onboarding.FirstRunRules
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.settings.ThemeMode
import com.publicshare.readlark.data.settings.SettingsStore
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import android.graphics.Color
import androidx.activity.SystemBarStyle
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import com.publicshare.readlark.playback.TouchYield
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.publicshare.readlark.importing.IncomingInbox
import com.publicshare.readlark.importing.IncomingShareHandler
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.AppNavHost
import com.publicshare.readlark.nowplaying.NowPlayingSource
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var inbox: IncomingInbox
    @Inject lateinit var shares: IncomingShareHandler
    @Inject lateinit var player: NowPlayingSource
    @Inject lateinit var appEvents: AppEvents
    @Inject lateinit var settingsStore: SettingsStore
    @Inject lateinit var library: LibraryDao
    @Inject lateinit var touch: TouchYield

    /** A finger down anywhere: a voice on the GPU gives the screen the GPU (owner, 12 Dec 2026). */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) touch.touched()
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openedByShare = takeShare() // one-shot: after rotation the inbox is already empty
        setContent {
            // F09: the app's own theme, applied in place (no restart, the audio untouched). Nothing is
            // drawn until settings load, so a Dark choice never flashes light at start.
            val settings by settingsStore.settings.collectAsState(initial = null)
            val mode = settings?.theme ?: return@setContent
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) { barsFor(dark) }
            // F11: ON1 only on a true first run; chosen once and kept across rotation and process death.
            var welcome by rememberSaveable { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) {
                if (welcome == null) {
                    val empty = library.observeLibrary().first().isEmpty()
                    val done = settingsStore.current().firstRunDone
                    welcome = FirstRunRules.startsWithWelcome(done, empty, openedByShare)
                }
            }
            val startsWithWelcome = welcome ?: return@setContent
            AudioReaderTheme(darkTheme = dark) {
                val nowPlaying by player.nowPlaying.collectAsState()
                AppNavHost(
                    startRoute = if (startsWithWelcome) Route.Onboarding else Route.Library,
                    events = appEvents.events,
                    nowPlaying = nowPlaying,
                    onPlayPause = player::playPause, // a user command (I5)
                    sendEvent = appEvents::send,
                )
            }
        }
    }

    /** System bar icons follow the app's theme, not only the phone's (light icons on dark). */
    private fun barsFor(dark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeShare()
    }

    /** A share forwarded by [ShareTargetActivity] (P2-02); extras on this intent are never trusted. */
    /** Hands a waiting share to the importer; true if there was one (F11-AT09: a share skips ON1). */
    private fun takeShare(): Boolean {
        val share = inbox.take() ?: return false
        shares.handle(share)
        return true
    }
}
