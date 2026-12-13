// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.publicshare.readlark.ui.screens.library.FirstImport
import com.publicshare.readlark.ui.screens.library.LibraryActions
import com.publicshare.readlark.ui.screens.library.LibraryScreen
import com.publicshare.readlark.ui.screens.library.LibraryUiState
import com.publicshare.readlark.ui.screens.library.LibraryBook
import com.publicshare.readlark.ui.components.BookCover
import com.publicshare.readlark.ui.components.BookRowStatus
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P3-27 (F11): ON1 asks nothing and offers two ways in; the first-run cards say F11's words. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class OnboardingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val log = mutableListOf<String>()

    @Test fun welcomeReadsAsHeadingPromiseAndTwoButtons() {
        compose.setContent {
            AudioReaderTheme { WelcomeScreen(WelcomeActions({ log += "add" }, { log += "sample" })) }
        }
        compose.onNodeWithText("Your PDFs, read aloud. Even with the screen off.")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText("Natural voices that run on your phone. Free, with no account and no ads.")
            .assertExists()
        compose.onNodeWithText("Exact resume").assertExists()
        // The hero is decoration: its example sentence is not read out.
        compose.onNodeWithText("The valley was quiet before dawn.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Add a PDF").performClick()
        compose.onNodeWithText("Try the sample").performClick()
        assertEquals(listOf("add", "sample"), log)
    }

    @Test fun offerStatesSizeOfflineAndLiveSpeed() {
        compose.setContent { AudioReaderTheme { FirstRunCardView(FirstRunCard.Offer(351, 1.4f), actions()) } }
        compose.onNodeWithText("Try the natural voice").assertExists()
        compose.onNodeWithText("Sounds closer to a person reading. One 351 MB download, then it works offline.")
            .assertExists()
        compose.onNodeWithText("Live up to 1.4x on this phone").assertExists()
        compose.onNodeWithText("Download on Wi-Fi").performClick()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(listOf("download", "not now"), log)
    }

    @Test fun offerBeforeABenchmarkSaysSo() {
        compose.setContent { AudioReaderTheme { FirstRunCardView(FirstRunCard.Offer(351, null), actions()) } }
        compose.onNodeWithText("Speed tested after download").assertExists()
    }

    @Test fun downloadShowsRealNumbersAndCancel() {
        compose.setContent {
            AudioReaderTheme { FirstRunCardView(FirstRunCard.Downloading(144, 351, wifiOnly = true), actions()) }
        }
        compose.onNodeWithText("41% · 144 of 351 MB · Wi-Fi only").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel"), log)
    }

    @Test fun firstPdfIsAScanOffersTheSample() {
        val scan = LibraryBook(
            "q", "The Quiet Engine", "312 pages", BookCover.Letter('Q', 0),
            BookRowStatus.Problem("This PDF has no text we can read. It looks like a scan.", danger = false),
        )
        compose.setContent {
            AudioReaderTheme {
                LibraryScreen(
                    LibraryUiState(books = listOf(scan), firstImport = FirstImport.Scan),
                    LibraryActions(onTrySample = { log += "sample" }),
                )
            }
        }
        compose.onNodeWithText("This PDF has no text we can read. It looks like a scan.").assertExists()
        compose.onNodeWithText("Try the sample").performScrollTo().performClick()
        assertEquals(listOf("sample"), log)
    }

    private fun actions() = FirstRunActions({ log += "download" }, { log += "not now" }, { log += "cancel" })
}
