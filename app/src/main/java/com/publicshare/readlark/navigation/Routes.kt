// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import kotlinx.serialization.Serializable

/**
 * Screens (U1 navigation model): one stack with the Library at home; the Reader is pushed on top
 * of it; Storage, Diagnostics, About and Licences are pushed from Settings.
 */
@Serializable
sealed interface Route {
    @Serializable data object Onboarding : Route

    @Serializable data object Library : Route

    @Serializable data object Paste : Route

    /** [docSha] is the document's key (A3 `Document.docSha`), never its title or path. */
    @Serializable data class Reader(val docSha: String) : Route

    @Serializable data object Voices : Route

    /** VO2 and VO3 for one voice: [voice] is its id (`kokoro`, `phonon`), never a file or a URL. */
    @Serializable data class VoiceDownload(val voice: String) : Route

    @Serializable data object Settings : Route

    @Serializable data object Storage : Route

    @Serializable data object Diagnostics : Route

    @Serializable data object About : Route

    @Serializable data object Licences : Route
}

/**
 * Sheets and the remove dialog. They are not back-stack destinations: the screen that opens one
 * holds it in its saved state, one at a time (U1: "Sheets never stack: opening one closes the
 * other"; 00-overview: screens restore their open sheet).
 */
@Serializable
sealed interface SheetRoute {
    @Serializable data class BookActions(val docSha: String) : SheetRoute

    @Serializable data class RemoveConfirm(val docSha: String) : SheetRoute

    /** LB4 Details (P4-05). */
    @Serializable data class BookDetails(val docSha: String) : SheetRoute

    /** LB4 Rename (P4-05). */
    @Serializable data class Rename(val docSha: String) : SheetRoute

    @Serializable data object Speed : SheetRoute

    @Serializable data object SleepTimer : SheetRoute

    @Serializable data object TextSize : SheetRoute

    /** The screen that opens this sheet. */
    val host: Route
        get() = when (this) {
            is BookActions, is RemoveConfirm, is BookDetails, is Rename -> Route.Library
            Speed, SleepTimer, TextSize -> Route.Reader(AppRoutes.SAMPLE_DOC_SHA)
        }

    companion object {
        /** A sheet as a saved-state string ("" for none), so it survives rotation and process death. */
        fun encode(sheet: SheetRoute?): String = when (sheet) {
            null -> ""
            is BookActions -> "book-actions:${sheet.docSha}"
            is RemoveConfirm -> "remove:${sheet.docSha}"
            is BookDetails -> "details:${sheet.docSha}"
            is Rename -> "rename:${sheet.docSha}"
            Speed -> "speed"
            SleepTimer -> "sleep-timer"
            TextSize -> "text-size"
        }

        fun decode(value: String): SheetRoute? {
            val (kind, arg) = value.split(':', limit = 2).let { it[0] to it.getOrNull(1) }
            return when (kind) {
                "book-actions" -> arg?.let(::BookActions)
                "remove" -> arg?.let(::RemoveConfirm)
                "details" -> arg?.let(::BookDetails)
                "rename" -> arg?.let(::Rename)
                "speed" -> Speed
                "sleep-timer" -> SleepTimer
                "text-size" -> TextSize
                else -> null
            }
        }
    }
}

/** Every route with sample arguments, for the debug menu and the route tests. */
object AppRoutes {
    /** Until the Library is built (P3-06), placeholders open this document. */
    const val SAMPLE_DOC_SHA = "0000000000000000000000000000000000000000000000000000000000000000"

    val screens: List<Route> = listOf(
        Route.Onboarding,
        Route.Library,
        Route.Paste,
        Route.Reader(SAMPLE_DOC_SHA),
        Route.Voices,
        Route.VoiceDownload("kokoro"),
        Route.Settings,
        Route.Storage,
        Route.Diagnostics,
        Route.About,
        Route.Licences,
    )

    val sheets: List<SheetRoute> = listOf(
        SheetRoute.BookActions(SAMPLE_DOC_SHA),
        SheetRoute.RemoveConfirm(SAMPLE_DOC_SHA),
        SheetRoute.BookDetails(SAMPLE_DOC_SHA),
        SheetRoute.Rename(SAMPLE_DOC_SHA),
        SheetRoute.Speed,
        SheetRoute.SleepTimer,
        SheetRoute.TextSize,
    )
}
