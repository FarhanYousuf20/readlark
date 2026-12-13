// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.publicshare.readlark.R
import com.publicshare.readlark.debug.menu.WithFakeModels
import org.junit.Test
import org.junit.runner.RunWith

/** P2-01 Done when, part 2: a UI test walks every route and sheet, and back from each. */
@RunWith(AndroidJUnit4::class)
class NavigationWalkTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val visited = mutableSetOf<String>()

    private fun heading(title: String): SemanticsNodeInteraction = compose.onNode(hasText(title) and isHeading())

    /** Taps the button [label] (its text or icon description) and checks the heading [title] shows. */
    /** ST1 is real (P4-13a): its rows carry the design's words; Licences (ST5) is under About (ST4). */
    private fun walkSettings(library: String) {
        val settings = title(Route.Settings)
        open(settings)
        listOf(
            R.string.settings_voice to Route.Voices,
            R.string.settings_storage to Route.Storage,
            R.string.settings_diagnostics to Route.Diagnostics,
        ).forEach { (label, route) ->
            open(context.getString(label), title(route))
            back(from = title(route), to = settings)
        }
        val about = title(Route.About)
        open(context.getString(R.string.settings_about), about)
        open(title(Route.Licences))
        back(from = title(Route.Licences), to = about)
        back(from = about, to = settings)
        back(from = settings, to = library)
    }

    private fun open(label: String, title: String = label) {
        val button = (hasText(label) or hasContentDescription(label)) and hasClickAction() and !isHeading()
        compose.onNode(button).performClick()
        shows(title)
    }

    private fun shows(title: String) {
        compose.waitForIdle()
        heading(title).assertIsDisplayed()
        visited += title
    }

    /** System back, then the screen [to] shows and [from] is gone. */
    /**
     * Back from [from] to [to]. With [keyboard] (Paste focuses its text field), the keyboard can open
     * after it was closed, so a first Back that only hid it is followed by one more, as e2e's paste test does.
     */
    private fun back(from: String, to: String, keyboard: Boolean = false) {
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        compose.waitForIdle()
        if (keyboard && compose.onAllNodes(hasText(from) and isHeading()).fetchSemanticsNodes().isNotEmpty()) {
            Espresso.pressBack()
            compose.waitForIdle()
        }
        heading(from).assertDoesNotExist()
        heading(to).assertIsDisplayed()
    }

    private fun title(route: Route) = context.getString(route.title())

    private fun title(sheet: SheetRoute) = context.getString(sheet.title())

    /** The Library is built (P4-04): fake books stand in, so a book opens the Reader. */
    @Test fun walksEveryRouteAndSheetAndBack() {
        compose.setContent { AudioReaderTheme { WithFakeModels { AppNavHost(Route.Library) } } }
        val library = title(Route.Library)
        heading(library).assertIsDisplayed()
        visited += library

        // The Reader (P4-08d) is headed by the book's title; its ways out are the voice, speed and
        // timer chips and the overflow's Text size.
        val reader = BOOK
        compose.onNode(hasText(BOOK)).performClick() // the row's text; the touch lands on the row
        shows(reader)
        val chips = listOf(
            context.getString(R.string.voice_chip_description, context.getString(R.string.voice_phone)) to
                title(Route.Voices),
            "Speed 1.0 times. Change speed" to title(SheetRoute.Speed), // the fake Reader's speed chip
            context.getString(R.string.timer_chip_off) to title(SheetRoute.SleepTimer),
        )
        chips.forEach { (label, opens) ->
            open(label, opens)
            back(from = opens, to = reader)
        }
        val more = hasContentDescription(context.getString(R.string.action_more)) and hasClickAction()
        compose.onNode(more).performClick()
        open(title(SheetRoute.TextSize))
        back(from = title(SheetRoute.TextSize), to = reader)
        back(from = reader, to = library)

        // Paste text sits in the overflow menu once there are books (F02); Voices is the voice chip.
        compose.onNode(hasContentDescription(context.getString(R.string.action_more))).performClick()
        open(title(Route.Paste))
        back(from = title(Route.Paste), to = library, keyboard = true)
        val chip = context.getString(R.string.voice_chip_description, context.getString(R.string.voice_phone))
        open(chip, title(Route.Voices))
        // VO1's Download opens VO2 for that voice (P5-05); the fake Voices offers both natural voices.
        val download = hasText(context.getString(R.string.action_download)) and hasClickAction()
        compose.onAllNodes(download).onFirst().performClick()
        shows(title(Route.VoiceDownload("kokoro")))
        back(from = title(Route.VoiceDownload("kokoro")), to = title(Route.Voices))
        back(from = title(Route.Voices), to = library)

        walkSettings(library)

        // LB4 (P4-05) is headed by the book's title. Details replaces it; Remove from library replaces
        // it with the LB5 dialog (sheets never stack).
        val longPress = { compose.onNode(hasText(BOOK) and !isHeading()).performTouchInput { longClick() } }
        longPress()
        shows(BOOK)
        open(context.getString(R.string.book_action_details), BOOK)
        compose.onNodeWithText(context.getString(R.string.book_details_pages)).assertIsDisplayed()
        back(from = BOOK, to = library)
        longPress()
        val remove = context.getString(R.string.remove_title, BOOK)
        open(context.getString(R.string.book_action_remove), remove)
        heading(BOOK).assertDoesNotExist()
        back(from = remove, to = library)

        val readerSheets = listOf(SheetRoute.Speed, SheetRoute.SleepTimer, SheetRoute.TextSize).map(::title)
        val screens = AppRoutes.screens - Route.Onboarding - Route.Reader(AppRoutes.SAMPLE_DOC_SHA)
        val expected = screens.map(::title) + readerSheets + listOf(BOOK, remove)
        assertEquals(expected.toSet(), visited)
    }

    private companion object {
        const val BOOK = "Book 01"
    }

    @Test fun onboardingLeadsToTheLibraryAndLeavesTheStack() {
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            AudioReaderTheme { WithFakeModels { AppNavHost(Route.Onboarding, navController = nav) } }
        }
        heading(context.getString(R.string.welcome_headline)).assertIsDisplayed() // ON1 is real (P4-15)
        open(context.getString(R.string.action_try_sample), title(Route.Library))
        compose.runOnIdle { assertNull(nav.previousBackStackEntry) } // back from the Library leaves the app
    }
}
