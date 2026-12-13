// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.ui.components.AppDialog
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.screens.library.BookActionsEvents
import com.publicshare.readlark.ui.screens.library.BookActionsSheet
import com.publicshare.readlark.ui.screens.library.BookDetailsSheet
import com.publicshare.readlark.ui.screens.library.RenameDialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.publicshare.readlark.R
import com.publicshare.readlark.importing.PasteOutcome
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.screens.paste.PasteActions
import com.publicshare.readlark.ui.screens.paste.PasteTextScreen

/** The only type the picker offers (F01 Picking: `OpenDocument`, `application/pdf`). */
internal val PDF_TYPES = arrayOf("application/pdf")

/**
 * LB1, LB2, LB4 and LB5 on real data (P4-04, P4-05): Add PDF and Choose file open the system picker,
 * a book opens the Reader (or E-IMP-05 when its copy is gone), long-press opens Book actions.
 */
internal fun NavGraphBuilder.libraryDestination(
    controller: NavHostController,
    startSheet: SheetRoute?,
    events: (AppEvent) -> Unit,
) {
    composable<Route.Library> {
        val screen: ScreenStateViewModel = viewModel()
        val first = controller.previousBackStackEntry == null
        LaunchedEffect(screen) { screen.seed(startSheet.takeIf { first }) }
        val library = LocalScreenModels.current.library()
        val state by library.state.collectAsState()
        val sheet by screen.sheet.collectAsState()
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(library::onPicked)
        }
        // No document picker on this phone (disabled, or a locked-down work profile): no crash (audit).
        LibraryEffects(library, controller, events) { runCatching { picker.launch(PDF_TYPES) } }
        val playing = LocalNowPlaying.current
        MiniPlayerHost(
            nowPlaying = playing.nowPlaying,
            onOpen = { controller.navigate(Route.Reader(it.docSha)) },
            onPlayPause = playing.onPlayPause,
        ) {
            LibraryScreen(
                state,
                LibraryActions(
                    onOpenBook = library::onOpen,
                    onBookActions = { screen.open(SheetRoute.BookActions(it)) },
                    onAddPdf = { runCatching { picker.launch(PDF_TYPES) } }, // no picker on this phone: no crash
                    onPasteText = { controller.navigate(Route.Paste) },
                    onTrySample = library::onTrySample,
                    onVoice = { controller.navigate(Route.Voices) },
                    onSettings = { controller.navigate(Route.Settings) },
                    onSupport = library::onSupport,
                    onNoThanks = library::onNoThanks,
                ),
                listState = screen.list,
            )
        }
        LibrarySheets(SheetRoute.decode(sheet), library, screen::open)
    }
}

/** Opens the Reader, or says the file is gone and offers [chooseFile] (E-IMP-05, F02-AT04). */
@Composable
private fun LibraryEffects(
    library: LibraryModel,
    controller: NavHostController,
    events: (AppEvent) -> Unit,
    chooseFile: () -> Unit,
) {
    val choose by rememberUpdatedState(chooseFile)
    LaunchedEffect(library) {
        library.effects.collect { effect ->
            when (effect) {
                is LibraryEffect.OpenReader -> controller.navigate(Route.Reader(effect.docSha))
                is LibraryEffect.FileMissing -> events(
                    AppEvent.Dialog(
                        R.string.error_imp_05_title,
                        R.string.error_imp_05,
                        R.string.action_choose_file,
                        dismiss = R.string.action_cancel,
                        icon = AppIcon.Folder,
                        code = "E-IMP-05",
                    ) { choose() },
                )
            }
        }
    }
}

/** LB4 Book actions, its Details, and the LB5 remove dialog, for the book they name. */
@Composable
private fun LibrarySheets(sheet: SheetRoute?, library: LibraryModel, open: (SheetRoute?) -> Unit) {
    val docSha = when (sheet) {
        is SheetRoute.BookActions -> sheet.docSha
        is SheetRoute.Rename -> sheet.docSha
        is SheetRoute.BookDetails -> sheet.docSha
        is SheetRoute.RemoveConfirm -> sheet.docSha
        else -> null
    }
    if (docSha == null) {
        SheetHost(sheet, open)
        return
    }
    var data by remember(docSha) { mutableStateOf<BookSheet?>(null) }
    LaunchedEffect(docSha) { data = library.sheet(docSha) ?: run { open(null); null } }
    val book = data ?: return
    when (sheet) {
        is SheetRoute.BookActions -> BookActionsSheet(
            book.actions,
            BookActionsEvents(
                onRename = { open(SheetRoute.Rename(docSha)) },
                onDetails = { open(SheetRoute.BookDetails(docSha)) },
                onRemove = { open(SheetRoute.RemoveConfirm(docSha)) },
                onDismiss = { open(null) },
            ),
            contentTag = "sheet-book-actions",
        )
        is SheetRoute.BookDetails -> BookDetailsSheet(book.details, { open(null) }, contentTag = "sheet-details")
        is SheetRoute.Rename -> RenameDialog(
            book.actions.title,
            onSave = {
                library.onRename(docSha, it)
                open(null)
            },
            onDismiss = { open(null) },
        )
        else -> AppDialog(
            title = stringResource(R.string.remove_title, book.actions.title),
            message = stringResource(R.string.remove_message, book.cacheMb),
            confirmLabel = stringResource(R.string.action_remove),
            onConfirm = {
                library.onRemove(docSha)
                open(null)
            },
            onDismissRequest = { open(null) },
            icon = AppIcon.Delete,
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = true,
        )
    }
}

/** LB3 Paste text (P4-04): Save stores the text and opens it in the Reader. */
internal fun NavGraphBuilder.pasteDestination(controller: NavHostController, events: (AppEvent) -> Unit) {
    composable<Route.Paste> {
        val paste = LocalScreenModels.current.paste()
        val state by paste.state.collectAsState()
        PasteOutcomes(paste, controller, events)
        PasteTextScreen(
            state,
            PasteActions(
                onTitle = paste::onTitle,
                onText = paste::onText,
                onSave = paste::onSave,
                onBack = { if (paste.onBack()) controller.popBackStack() },
                onDiscard = { controller.popBackStack() },
                onKeepEditing = paste::onKeepEditing,
            ),
        )
    }
}

@Composable
private fun PasteOutcomes(paste: PasteModel, controller: NavHostController, events: (AppEvent) -> Unit) {
    LaunchedEffect(paste) {
        paste.done.collect { outcome ->
            when (outcome) {
                is PasteOutcome.Saved -> {
                    controller.navigate(Route.Reader(outcome.docSha)) { popUpTo<Route.Paste> { inclusive = true } }
                    if (outcome.alreadyInLibrary) events(AppEvent.Snackbar(R.string.import_already_in_library))
                }
                PasteOutcome.NoSpace -> events(
                    AppEvent.Dialog(
                        R.string.error_sto_02_title,
                        R.string.error_sto_02,
                        R.string.action_open_storage,
                        dismiss = R.string.action_not_now,
                        code = "E-STO-02",
                    ) { controller.navigate(Route.Storage) },
                )
                PasteOutcome.TooLong, PasteOutcome.Failed -> events(AppEvent.Snackbar(R.string.paste_save_failed))
            }
        }
    }
}
