// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P1-06 (06d): snackbar timing (SH3: 6 s, 10 s with an action), the TalkBack timeout rule
 * (ACCESSIBILITY.md), one snackbar at a time, and the dialog and sheet actions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OverlayBehaviourTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val host = AppSnackbarHostState()
    private lateinit var scope: CoroutineScope

    private fun setHost(accessibility: AccessibilityManager? = null) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            scope = rememberCoroutineScope()
            AudioReaderTheme {
                if (accessibility == null) {
                    AppSnackbarHost(host)
                } else {
                    CompositionLocalProvider(LocalAccessibilityManager provides accessibility) { AppSnackbarHost(host) }
                }
            }
        }
    }

    private fun show(message: String, action: String? = null, into: MutableList<SnackbarResult>) {
        scope.launch { into += host.show(message, action) }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun showing(text: String) =
        compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun plainSnackbarStaysSixSeconds() {
        setHost(NoTalkBack)
        val results = mutableListOf<SnackbarResult>()
        show("Storage is full.", into = results)
        compose.mainClock.advanceTimeBy(SNACKBAR_MILLIS - 100)
        assertTrue(showing("Storage is full."))
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
        assertEquals(listOf(SnackbarResult.Dismissed), results)
        assertTrue(!showing("Storage is full."))
    }

    @Test fun snackbarWithActionStaysTenSeconds() {
        setHost(NoTalkBack)
        val results = mutableListOf<SnackbarResult>()
        show("Something went wrong.", "Details", results)
        compose.mainClock.advanceTimeBy(SNACKBAR_ACTION_MILLIS - 100)
        assertTrue(showing("Something went wrong."))
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
        assertEquals(listOf(SnackbarResult.Dismissed), results)
    }

    @Test fun withTalkBackAnActionSnackbarWaitsUntilItIsUsed() {
        setHost(TalkBackUntilDismissed)
        val results = mutableListOf<SnackbarResult>()
        show("Something went wrong.", "Details", results)
        compose.mainClock.advanceTimeBy(60_000)
        assertTrue(showing("Something went wrong."))
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Details").performClick()
        compose.waitForIdle()
        assertEquals(listOf(SnackbarResult.ActionPerformed), results)
    }

    @Test fun aNewerSnackbarReplacesTheOlder() {
        setHost(NoTalkBack)
        val results = mutableListOf<SnackbarResult>()
        show("First.", into = results)
        show("Second.", into = results)
        compose.mainClock.advanceTimeByFrame()
        assertEquals(listOf(SnackbarResult.Dismissed), results)
        assertTrue(showing("Second.") && !showing("First."))
    }

    @Test fun snackbarIsAPoliteLiveRegion() {
        setHost()
        show("Storage is full.", into = mutableListOf())
        val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNode(polite).assertExists()
    }

    @Test fun dialogButtonsReportAndTitleIsAHeading() {
        val log = mutableListOf<String>()
        compose.setContent {
            AudioReaderTheme {
                AppDialog(
                    title = "Remove \"The Quiet Engine\"?",
                    message = "This removes the book.",
                    confirmLabel = "Remove",
                    onConfirm = { log += "remove" },
                    onDismissRequest = { log += "cancel" },
                    dismissLabel = "Cancel",
                    destructive = true,
                )
            }
        }
        compose.onNode(isHeading()).assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf("cancel", "remove"), log)
    }

    @Test fun sheetTitleIsAHeadingAndCloseDismisses() {
        var dismissed = 0
        compose.setContent {
            AudioReaderTheme {
                AppBottomSheet(title = "Sleep timer", closeLabel = "Close", onDismiss = { dismissed++ }) {}
            }
        }
        compose.onNode(isHeading()).assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.waitForIdle()
        assertEquals(1, dismissed)
    }
}

private object NoTalkBack : AccessibilityManager {
    override fun calculateRecommendedTimeoutMillis(
        originalTimeoutMillis: Long,
        containsIcons: Boolean,
        containsText: Boolean,
        containsControls: Boolean,
    ) = originalTimeoutMillis
}

/** What Android returns with TalkBack on and "Time to take action" set to as long as needed. */
private object TalkBackUntilDismissed : AccessibilityManager {
    override fun calculateRecommendedTimeoutMillis(
        originalTimeoutMillis: Long,
        containsIcons: Boolean,
        containsText: Boolean,
        containsControls: Boolean,
    ) = if (containsControls) Long.MAX_VALUE else originalTimeoutMillis
}
