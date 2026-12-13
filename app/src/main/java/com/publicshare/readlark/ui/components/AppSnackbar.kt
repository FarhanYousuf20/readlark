// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.ui.theme.Spacing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/** One snackbar on screen: its words, its optional action, and how it ended. */
@Stable
class SnackbarMessage internal constructor(val message: String, val actionLabel: String?) {
    internal val result = CompletableDeferred<SnackbarResult>()

    fun performAction() {
        result.complete(SnackbarResult.ActionPerformed)
    }

    fun dismiss() {
        result.complete(SnackbarResult.Dismissed)
    }
}

/**
 * Holds the one snackbar on screen (DESIGN_SYSTEM.md › Snackbar). A newer message replaces the
 * older one at once, which ends as [SnackbarResult.Dismissed]. Call [show] from the UI thread.
 */
@Stable
class AppSnackbarHostState {
    var current: SnackbarMessage? by mutableStateOf(null)
        private set

    /** Shows [message] and suspends until it is dismissed, replaced or its action is tapped. */
    suspend fun show(message: String, actionLabel: String? = null): SnackbarResult {
        current?.dismiss()
        val next = SnackbarMessage(message, actionLabel)
        current = next
        try {
            return next.result.await()
        } finally {
            next.dismiss() // a cancelled caller takes its snackbar with it
            if (current === next) current = null
        }
    }
}

/**
 * Shows [state]'s snackbar for 6 s, or 10 s with an action. With TalkBack on, the time is what
 * Android recommends for the user's accessibility timeout (ACCESSIBILITY.md): for a snackbar with
 * an action that is never shorter, and can be "until dismissed", so the action can be reached.
 * The caller places it above the mini player and the player controls, never over them.
 */
@Composable
fun AppSnackbarHost(state: AppSnackbarHostState, modifier: Modifier = Modifier) {
    val message = state.current ?: return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        val hasAction = message.actionLabel != null
        val base = if (hasAction) SNACKBAR_ACTION_MILLIS else SNACKBAR_MILLIS
        val millis = accessibility?.calculateRecommendedTimeoutMillis(
            base,
            containsIcons = false,
            containsText = true,
            containsControls = hasAction,
        ) ?: base
        if (millis == Long.MAX_VALUE) return@LaunchedEffect
        delay(millis)
        message.dismiss()
    }
    AppSnackbar(message.message, modifier, message.actionLabel, message::performAction)
}

/** The snackbar itself: `ink` ground, `paper` text, `radius-md`; announced politely. */
@Composable
fun AppSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.small,
        color = colors.onBackground,
        contentColor = colors.background,
    ) {
        Row(
            Modifier.padding(
                start = Spacing.space4,
                // The action's own 12 dp padding then ends its word 16 dp from the edge, as the
                // SH3 mockup's (padding 0 8px, margin-right -8px inside a 16px padding).
                end = if (actionLabel != null) Spacing.space1 else Spacing.space4,
                top = Spacing.space1,
                bottom = Spacing.space1,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = MaterialTheme.typography.labelLarge.fontSize,
                    lineHeight = MaterialTheme.typography.labelLarge.lineHeight,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = ComponentDimens.snackbarTextPadding),
            )
            if (actionLabel != null) TextLinkButton(actionLabel, onAction, color = colors.background)
        }
    }
}

/** SH3: 6 s, or 10 s with an action. */
const val SNACKBAR_MILLIS = 6_000L
const val SNACKBAR_ACTION_MILLIS = 10_000L
