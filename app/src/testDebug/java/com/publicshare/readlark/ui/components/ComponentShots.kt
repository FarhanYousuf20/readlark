// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)

package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Spacing
import org.hamcrest.Description
import org.hamcrest.TypeSafeMatcher

/** Goldens live beside the tests; DESIGN_SYSTEM.md components are approved from these images. */
const val GOLDEN_DIR = "src/testDebug/screenshots/components"

/** TEST_STRATEGY §4 stage 2: a change over 0.5% of pixels fails until re-recorded on purpose. */
internal val shotOptions = RoborazziOptions(
    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f),
)

/**
 * The one exemption: text contrast on a disabled control. WCAG 1.4.3 exempts inactive components,
 * and tokens.json defines `ink-disabled` as "disabled text and icons only (exempt from contrast)";
 * ACCESSIBILITY.md lists the disabled Save button as an expected hit. Enabled text is never exempt.
 */
private val disabledTextContrast = object : TypeSafeMatcher<AccessibilityViewCheckResult>() {
    override fun describeTo(description: Description) {
        description.appendText("text contrast on a disabled element")
    }

    override fun matchesSafely(item: AccessibilityViewCheckResult): Boolean =
        item.sourceCheckClass == TextContrastCheck::class.java &&
            disabledHere(item.element)

    /** The element or any ancestor is disabled (Compose marks the button, not its label). */
    private fun disabledHere(element: ViewHierarchyElement?): Boolean {
        var e: ViewHierarchyElement? = element
        while (e != null) {
            if (!e.isEnabled) return true
            e = e.parentView
        }
        return false
    }
}

/** ATF on every capture; TEST_STRATEGY §4: any finding (warning or error) fails the build. */
internal val a11y = RoborazziATFAccessibilityCheckOptions(
    checker = RoborazziATFAccessibilityChecker(
        preset = AccessibilityCheckPreset.LATEST,
        suppressions = disabledTextContrast,
    ),
    failureLevel = RoborazziATFAccessibilityChecker.CheckLevel.Warning,
)

/**
 * Renders [content] as a component sheet in [variant], records or verifies the golden
 * `<name>_<variant>.png`, and runs the accessibility checks on it. [margin] is the space around the
 * content: 12 dp for the floating players, as they sit on screen.
 */
fun AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>.shoot(
    name: String,
    variant: ShotVariant,
    margin: Dp = Spacing.space4,
    content: @Composable ColumnScope.() -> Unit,
) {
    mainClock.autoAdvance = false // freeze the preparing arc so goldens are stable
    setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, variant.fontScale)) {
            AudioReaderTheme(darkTheme = variant.dark) {
                Column(
                    modifier = Modifier
                        .width(SHEET_WIDTH)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(margin)
                        .testTag(SHEET_TAG),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space4),
                    content = content,
                )
            }
        }
    }
    mainClock.advanceTimeByFrame()
    waitForIdle()
    onNodeWithTag(SHEET_TAG).captureRoboImage("$GOLDEN_DIR/${name}_${variant.name.lowercase()}.png", shotOptions)
    onRoot().checkRoboAccessibility(a11y, shotOptions)
}

/** A `deep` ground, where the play button and player-card chips always sit. */
@Composable
fun OnDeep(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.extended.deep, MaterialTheme.shapes.extraLarge)
            .padding(Spacing.space4),
        verticalArrangement = Arrangement.spacedBy(Spacing.space4),
        content = content,
    )
}

private val SHEET_WIDTH = Spacing.space12 * 7 + Spacing.space6 // 360 dp, the design width
private const val SHEET_TAG = "component-sheet"
