// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** P1-08: every code can be reached in the drawer and opens its placeholder; overrides toggle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DebugMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val overrides = DebugDevOverrides(context).also {
        File(context.cacheDir, DebugDevOverrides.FILE_NAME).delete()
        it.reset()
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNodeWithTag(DRAWER_TAG).performScrollToNode(matcher)
    }

    @Test fun everyCodeIsInTheDrawerAndOpensItsPlaceholder() {
        compose.setContent { DebugMenu(overrides, MenuLaunch()) }
        DemoScreens.all.forEach { screen ->
            scrollTo(hasTestTag("screen-${screen.code}"))
            compose.onNodeWithTag("screen-${screen.code}").assertIsDisplayed()
        }
        scrollTo(hasTestTag("screen-SY1-notification"))
        compose.onNodeWithTag("screen-SY1-notification").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(PLACEHOLDER_TAG).assertTextEquals("SY1-notification")
        compose.onNodeWithText("Not built yet").assertIsDisplayed()
    }

    @Test fun everyRouteAndSheetIsInTheDrawerAndOpens() {
        // P2-01 Done when, part 1: the debug menu opens every route.
        compose.setContent { DebugMenu(overrides, MenuLaunch()) }
        routeScreens.forEach { screen ->
            scrollTo(hasTestTag("screen-${screen.code}"))
            compose.onNodeWithTag("screen-${screen.code}").assertIsDisplayed()
        }
        scrollTo(hasTestTag("screen-route-Settings"))
        compose.onNodeWithTag("screen-route-Settings").performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Settings") and isHeading()).assertIsDisplayed()
    }

    @Test fun aSheetEntryOpensTheSheetOverItsScreen() {
        compose.setContent { DebugMenu(overrides, MenuLaunch(screen = "sheet-Speed")) }
        compose.waitForIdle()
        compose.onNode(hasText("Speed") and isHeading()).assertIsDisplayed()
        compose.onNode(hasText("Book 01") and isHeading()).assertExists() // the Reader, headed by its book
    }

    @Test fun aLaunchExtraOpensTheScreenWithTheDrawerClosed() {
        compose.setContent { DebugMenu(overrides, MenuLaunch(screen = "SY2-lockscreen", theme = ThemeMode.Dark)) }
        compose.onNodeWithTag(PLACEHOLDER_TAG).assertTextEquals("SY2-lockscreen")
        compose.onNodeWithTag(DRAWER_TAG).assertIsNotDisplayed() // composed off screen while closed
    }

    @Test fun togglesChangeTheOverrides() {
        compose.setContent { DebugMenu(overrides, MenuLaunch()) }
        scrollTo(hasText("Fake R 0.6"))
        compose.onNodeWithText("Fake R 0.6").performClick()
        scrollTo(hasText("Behave as a 32-bit phone"))
        compose.onNodeWithText("Behave as a 32-bit phone").performClick()
        compose.waitForIdle()
        assertTrue(overrides.state.value.force32Bit)
        assertTrue(overrides.state.value.fakeSynthRealTimeFactor == 0.6)
        assertTrue(File(context.cacheDir, DebugDevOverrides.FILE_NAME).isFile)
    }
}
