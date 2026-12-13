// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1-06 (part 06b): goldens in light, dark and font 2.0 plus the accessibility checks, for the book
 * row, empty states, switch rows, segmented switches and the speed slider. Copy is sample data in
 * the words of the mockups (LB1, LB2, LB1-empty, SH2, ST1, RD1, PL3).
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h2400dp-xhdpi")
class ComponentScreenshot06bTest(private val variant: ShotVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun bookRows() = compose.shoot("book-rows", variant) {
        BookRow(
            "The Quiet Engine", "Playing · 312 pages · today", BookCover.Letter('Q', 0),
            BookRowStatus.Listening(41), {}, {}, current = true,
        )
        BookRow(
            "Field Notes on Rivers", "Finished · 88 pages · 3 days ago", BookCover.Letter('F', 1),
            BookRowStatus.Finished, {}, {},
        )
        BookRow(
            "Quarterly report Q3", "Pasted text · 12,400 characters · new", BookCover.Symbol(AppIcon.ContentPaste, 2),
            BookRowStatus.New, {}, {},
        )
        BookRow(
            "Scanned contract", "", BookCover.Letter('S', 3),
            BookRowStatus.Problem("No readable text: looks like a scan", danger = false), {}, {},
        )
        BookRow(
            "Board minutes March", "", BookCover.Letter('B', 0),
            BookRowStatus.Problem("Couldn't open this PDF", danger = true, actionLabel = "Remove"), {}, {},
        )
    }

    // One importing row per sheet, as recorded in 06b; each Cancel now names its book.
    @Test fun bookRowCopying() = compose.shoot("book-row-copying", variant) {
        BookRow(
            "Field Notes on Rivers", "Copying file…", BookCover.Letter('F', 0),
            BookRowStatus.Importing(null) {}, {}, {}, current = true,
        )
    }

    @Test fun bookRowReadingPages() = compose.shoot("book-row-reading", variant) {
        BookRow(
            "The Quiet Engine", "Reading pages… 24 of 312", BookCover.Letter('Q', 1),
            BookRowStatus.Importing(0.08f) {}, {}, {},
        )
    }

    @Test fun emptyWelcome() = compose.shoot("empty-welcome", variant) {
        EmptyState(
            icon = AppIcon.Headphones,
            title = "Add a PDF to start listening",
            message = "Your books stay on this phone. Nothing is uploaded.",
        ) {
            PrimaryButton("Add PDF", {}, icon = AppIcon.Add, modifier = Modifier.fillMaxWidth())
            OutlineButton("Paste text", {}, icon = AppIcon.ContentPaste, modifier = Modifier.fillMaxWidth())
        }
    }

    @Test fun emptyQuiet() = compose.shoot("empty-quiet", variant) {
        EmptyState(icon = AppIcon.Info, message = "Nothing logged in the last 7 days.")
    }

    @Test fun switchRows() = compose.shoot("switch-rows", variant) {
        SwitchRow(
            "Hide title on lock screen", false, {},
            icon = AppIcon.Shield, supporting = "Shows \"Readlark · Listening\"",
        )
        SwitchRow("Download on Wi-Fi only", true, {}, icon = AppIcon.Wifi)
    }

    @Test fun segmentedSwitches() = compose.shoot("segmented-switches", variant) {
        IconSegmentedSwitch(
            listOf(IconSegment(AppIcon.Description, "Page view"), IconSegment(AppIcon.Notes, "Text view")),
            selected = 0, onSelect = {}, groupLabel = "View",
        )
        TextSegmentedSwitch(listOf("System", "Light", "Dark"), selected = 0, onSelect = {}, groupLabel = "Theme")
    }

    @Test fun speedSliderLive() = compose.shoot("speed-slider-live", variant) {
        SpeedSlider(speed = 1.2f, onSpeedChange = {}, liveLimit = 1.4f)
    }

    @Test fun speedSliderSystemVoice() = compose.shoot("speed-slider-system", variant) {
        SpeedSlider(speed = 2.0f, onSpeedChange = {}, liveLimit = null)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ShotVariant.entries.map { arrayOf(it) }
    }
}

