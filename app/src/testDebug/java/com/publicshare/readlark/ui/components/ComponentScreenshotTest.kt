// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1-06 (part 06a): Roborazzi goldens in light, dark and font 2.0, plus the accessibility checks,
 * for buttons, chips, the play button (with the preparing arc), status tags and banners.
 * Copy here is sample data in the words of the mockups.
 */
@OptIn(ExperimentalLayoutApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h2000dp-xhdpi")
class ComponentScreenshotTest(private val variant: ShotVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun buttons() = compose.shoot("buttons", variant) {
        PrimaryButton("Add a PDF", {}, icon = AppIcon.Add)
        PrimaryButton("Download", {}, enabled = false)
        OutlineButton("Choose another file", {})
        OutlineButton("Retry", {}, enabled = false)
        TextLinkButton("Use for all books", {})
        DangerButton("Remove", {})
    }

    @Test fun chips() = compose.shoot("chips", variant) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
            // Light-ground samples (ST1, PL3); the on-deep row below has its own values, so no label repeats.
            ValueChip("Phone voice", "Voice: Phone voice. Change voice", {}, icon = AppIcon.GraphicEq)
            ValueChip("1.0x", "Speed 1.0 times. Change speed", {})
            ValueChip("1.4", "1.4 times", {}, selected = true)
        }
        OnDeep {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                ValueChip("1.2x", "Speed 1.2 times. Change speed", {}, onDeep = true)
                ValueChip(
                    "30:00", "Sleep timer, 30 minutes left", {},
                    icon = AppIcon.Bedtime, onDeep = true, tabularDigits = true,
                )
                ValueChip("Natural", "Voice: Natural. Change voice", {}, icon = AppIcon.GraphicEq, onDeep = true)
            }
        }
    }

    // One of each label per sheet, as on a real screen (ATF flags repeated labels).
    @Test fun playButtonLarge() = compose.shoot("play-button-large", variant) {
        OnDeep {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.space6)) {
                PlayButton(PlayButtonState.Play, {})
                PlayButton(PlayButtonState.Pause, {})
                PlayButton(PlayButtonState.Preparing, {})
            }
        }
    }

    @Test fun playButtonSmall() = compose.shoot("play-button-small", variant) {
        OnDeep {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.space6)) {
                PlayButton(PlayButtonState.Play, {}, size = PlayButtonSize.Small)
                PlayButton(PlayButtonState.Pause, {}, size = PlayButtonSize.Small)
                PlayButton(PlayButtonState.Preparing, {}, size = PlayButtonSize.Small)
            }
        }
    }

    @Test fun playButtonDisabled() = compose.shoot("play-button-disabled", variant) {
        OnDeep { PlayButton(PlayButtonState.Play, {}, enabled = false) }
    }

    @Test fun statusTags() = compose.shoot("status-tags", variant) {
        StatusTag(StatusTagKind.Live, "Live up to 1.4x")
        StatusTag(StatusTagKind.Ahead, "Prepares ahead above")
        StatusTag(StatusTagKind.Unavailable, "Not on this phone")
    }

    @Test fun banners() = compose.shoot("banners", variant) {
        Banner(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Cooling down…") }
                append(" Audio continues by itself in a moment.")
            },
            BannerKind.Warning,
        )
        Banner("12 pages are scanned images, so they are skipped.", BannerKind.Info, actionLabel = "Details")
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ShotVariant.entries.map { arrayOf(it) }
    }
}
