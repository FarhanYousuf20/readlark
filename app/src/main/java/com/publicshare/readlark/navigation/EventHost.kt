// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.publicshare.readlark.ui.components.AppDialog
import com.publicshare.readlark.ui.components.AppSnackbarHost
import com.publicshare.readlark.ui.components.AppSnackbarHostState
import com.publicshare.readlark.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Carries out [AppEvent]s over [content]: opens routes, shows snackbars (SH3, one at a time) and
 * one dialog. Placed around the whole nav host so messages survive moving between screens.
 */
@Suppress("SpreadOperator") // a dialog title's one or two format arguments
@Composable
fun EventHost(events: Flow<AppEvent>, navController: NavHostController, content: @Composable () -> Unit) {
    val snackbars = remember { AppSnackbarHostState() }
    val clearance = remember { BottomClearance() }
    val dialogs = remember { mutableStateListOf<AppEvent.Dialog>() }
    val resources = LocalContext.current.resources
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is AppEvent.Open -> open(navController, event.route)
                is AppEvent.Snackbar -> if (event.code == null || SessionNotices.firstTime(event.code)) launch {
                    val action = event.action?.let(resources::getString)
                    val result = snackbars.show(resources.message(event), action)
                    if (result == SnackbarResult.ActionPerformed) event.onAction()
                }
                is AppEvent.Dialog -> dialogs += event // never two at once: it waits behind the open one
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBottomClearance provides clearance, content = content)
        // Above the mini player when one is docked (it already includes the navigation bar).
        val above = if (clearance.height > 0.dp) {
            Modifier.padding(bottom = clearance.height)
        } else {
            Modifier.navigationBarsPadding()
        }
        AppSnackbarHost(
            snackbars,
            Modifier
                .align(Alignment.BottomCenter)
                .then(above)
                .padding(start = Spacing.space3, end = Spacing.space3, bottom = Spacing.space2), // SH3: bottom 24 px
        )
    }
    dialogs.firstOrNull()?.let { d ->
        AppDialog(
            title = stringResource(d.title, *d.titleArgs.toTypedArray()), // a title's one or two arguments
            message = stringResource(d.message, *d.messageArgs.toTypedArray()),
            confirmLabel = stringResource(d.confirm),
            onConfirm = {
                dialogs.remove(d)
                d.onConfirm()
            },
            onDismissRequest = { dialogs.remove(d) },
            icon = d.icon,
            dismissLabel = d.dismiss?.let { stringResource(it) },
        )
    }
}

/** The snackbar's words, with its format arguments if it has any. */
@Suppress("SpreadOperator") // a one- or two-item array, once per snackbar
private fun android.content.res.Resources.message(event: AppEvent.Snackbar): String =
    if (event.args.isEmpty()) getString(event.message) else getString(event.message, *event.args.toTypedArray())

/**
 * Opens [route] from an event (a share, a notification). Single-top, so a repeated event does not
 * stack copies; but a Reader for another book is a new Reader (single-top would reuse the open one,
 * its ViewModel and all, and keep showing the old book: SY4), and the same book's Reader stays.
 */
private fun open(navController: NavHostController, route: Route) {
    val here = navController.currentBackStackEntry
    val sameReader = route is Route.Reader && here?.arguments?.getString(READER_ARG) == route.docSha &&
        here.destination.hasRoute(Route.Reader::class)
    if (!sameReader) navController.navigate(route) { launchSingleTop = route !is Route.Reader }
}

/** The name of [Route.Reader]'s argument, as navigation stores it. */
private const val READER_ARG = "docSha"
