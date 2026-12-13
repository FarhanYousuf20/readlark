// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import com.publicshare.readlark.ui.screens.onboarding.WelcomeActions
import com.publicshare.readlark.ui.screens.onboarding.WelcomeScreen
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import com.publicshare.readlark.ui.screens.settings.LicencesScreen
import com.publicshare.readlark.ui.screens.settings.LicenceScreen
import com.publicshare.readlark.ui.screens.settings.AboutScreen
import com.publicshare.readlark.ui.screens.settings.AboutActions
import com.publicshare.readlark.ui.screens.settings.DiagnosticsScreen
import com.publicshare.readlark.ui.screens.settings.DiagnosticsActions
import com.publicshare.readlark.ui.screens.settings.StorageScreen
import com.publicshare.readlark.ui.screens.settings.StorageActions
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.publicshare.readlark.ui.screens.player.SpeedSheet
import com.publicshare.readlark.ui.screens.player.SpeedSheetEvents
import com.publicshare.readlark.ui.screens.settings.SettingsActions
import com.publicshare.readlark.ui.screens.settings.SettingsScreen

/**
 * ST1 on real settings (P4-13a). Default speed opens PL3 without "Use for all books" (owner, 5 Dec
 * 2026); the sheet survives process death like every sheet (P2-03).
 */
internal fun NavGraphBuilder.settingsDestination(nav: Navigator) {
    composable<Route.Settings> {
        val screen: ScreenStateViewModel = viewModel()
        val model = LocalScreenModels.current.settings()
        val state by model.state.collectAsState()
        val sheet by screen.sheet.collectAsState()
        val c = nav.controller
        SettingsScreen(
            state,
            SettingsActions(
                onBack = { c.popBackStack() },
                onVoice = { c.navigate(Route.Voices) },
                onDefaultSpeed = { screen.open(SheetRoute.Speed) },
                onTheme = model::onTheme,
                onHideTitle = model::onHideTitle,
                onNoBackup = model::onNoBackup,
                onMobileData = model::onMobileData,
                onStorage = { c.navigate(Route.Storage) },
                onDiagnostics = { c.navigate(Route.Diagnostics) },
                onAbout = { c.navigate(Route.About) },
            ),
        )
        if (SheetRoute.decode(sheet) == SheetRoute.Speed) {
            val speed by model.speed.collectAsState()
            val events = SpeedSheetEvents(onSpeed = model::onDefaultSpeed, onUseForAll = null) { screen.open(null) }
            SpeedSheet(speed, events)
        }
    }
}

/** ST2 on real data (P4-13b). Remove voice arrives with the natural voice (Phase 5); Download opens Voices. */
internal fun NavGraphBuilder.storageDestination(nav: Navigator) {
    composable<Route.Storage> {
        val model = LocalScreenModels.current.storage()
        val state by model.state.collectAsState()
        StorageScreen(
            state,
            StorageActions(
                onBack = { nav.controller.popBackStack() },
                onDownloadVoice = { nav.controller.navigate(Route.Voices) },
                onRemoveVoice = model::onRemoveVoice,
                onClearCache = model::onClearCache,
            ),
        )
    }
}

/** ST3 on the real ring log (P4-14a). */
internal fun NavGraphBuilder.diagnosticsDestination(nav: Navigator) {
    composable<Route.Diagnostics> {
        val model = LocalScreenModels.current.diagnostics()
        val state by model.state.collectAsState()
        DiagnosticsScreen(
            state,
            DiagnosticsActions(
                onBack = { nav.controller.popBackStack() },
                onShare = model::onShare,
                onClear = model::onClear,
            ),
        )
    }
}

/** ST4 on real data (P4-14b): links open the browser; Licences opens ST5. */
internal fun NavGraphBuilder.aboutDestination(nav: Navigator) {
    composable<Route.About> {
        val model = LocalScreenModels.current.about()
        AboutScreen(
            model.version,
            AboutActions(
                onBack = { nav.controller.popBackStack() },
                onSource = model::onSource,
                onPrivacy = model::onPrivacy,
                onLicences = { nav.controller.navigate(Route.Licences) },
                onSupport = model::onSupport,
            ),
        )
    }
}

/**
 * ST5 (P4-14b): every licence, generated at build time; a row opens its full text, and Back returns
 * to the list. Which one is open survives process death.
 */
internal fun NavGraphBuilder.licencesDestination(nav: Navigator) {
    composable<Route.Licences> {
        val model = LocalScreenModels.current.about()
        val entries by model.licences.collectAsState()
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        val entry = open?.let { id -> entries.firstOrNull { it.id == id } }
        if (entry != null) {
            BackHandler { open = null }
            LicenceScreen(entry, onBack = { open = null })
        } else {
            LicencesScreen(entries, onOpen = { open = it.id }, onBack = { nav.controller.popBackStack() })
        }
    }
}

/**
 * ON1 on real data (P4-15): either button ends first run and leaves for the Library, which ON1 is
 * then removed from under. A picked PDF imports and its Reader opens on top when page 1 is ready;
 * a cancelled picker lands on the empty Library (F11 step 2).
 */
internal fun NavGraphBuilder.welcomeDestination(nav: Navigator) {
    composable<Route.Onboarding> {
        val model = LocalScreenModels.current.welcome()
        val toLibrary = {
            nav.controller.navigate(Route.Library) { popUpTo<Route.Onboarding> { inclusive = true } }
        }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            toLibrary()
            uri?.let(model::onPicked)
        }
        WelcomeScreen(
            WelcomeActions(
                onAddPdf = {
                    model.onLeave()
                    // No document picker on this phone: no crash, and not left on Welcome (audit UI-01).
                    runCatching { picker.launch(PDF_TYPES) }.onFailure { toLibrary() }
                },
                onTrySample = {
                    model.onTrySample()
                    toLibrary()
                },
            ),
        )
    }
}
