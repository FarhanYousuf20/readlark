// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.annotation.StringRes
import com.publicshare.readlark.ui.components.AppIcon

/** One-time things the app asks the navigation host to do: open a route, or tell the user something. */
sealed interface AppEvent {
    data class Open(val route: Route) : AppEvent

    /**
     * A snackbar (SH3); [onAction] runs when the user taps [action]. With a [code] (an error code
     * such as "E-TTS-01") it shows at most once per session (SH3 edge case).
     */
    class Snackbar(
        @param:StringRes val message: Int,
        @param:StringRes val action: Int? = null,
        val code: String? = null,
        /** Format arguments of [message] ("Removed. %1$d MB freed."). */
        val args: List<Any> = emptyList(),
        val onAction: () -> Unit = {},
    ) : AppEvent

    /**
     * A dialog (SH3): one action, or the action plus [dismiss] ("Not now"); [onConfirm] runs when
     * the user takes the action. A dialog that arrives while one is open waits its turn.
     */
    @Suppress("LongParameterList") // a dialog's parts; all but the title, message and action have defaults
    class Dialog(
        @param:StringRes val title: Int,
        @param:StringRes val message: Int,
        @param:StringRes val confirm: Int,
        @param:StringRes val dismiss: Int? = null,
        val icon: AppIcon? = null,
        /** Format arguments of [title] ("Start %1$s again from the beginning?"). */
        val titleArgs: List<Any> = emptyList(),
        /** Format arguments of [message] ("This frees %1$s MB."). */
        val messageArgs: List<Any> = emptyList(),
        /** The error catalogue code ("E-STO-02") when this dialog shows one: logged as `error_shown` (F10). */
        val code: String? = null,
        val onConfirm: () -> Unit,
    ) : AppEvent
}
