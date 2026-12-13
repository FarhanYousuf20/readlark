// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.publicshare.readlark.ui.theme.Spacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P1-06 (part 06d): goldens in light, dark and font 2.0 plus the accessibility checks, for the
 * snackbar (SH3), the dialog card (SH3 locked, LB5 remove) and the sheet surface (PL4), drawn
 * without their windows. Copy comes from the error catalogue (00-overview-and-errors.md) and the
 * mockups. One snackbar per sheet, as only one shows at a time.
 */
@OptIn(ExperimentalLayoutApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h2000dp-xhdpi")
class ComponentScreenshot06dTest(private val variant: ShotVariant) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun snackbarWithAction() = compose.shoot("snackbar-action", variant, Spacing.space3) {
        AppSnackbar("The natural voice stopped working, so we switched to your phone's voice.", actionLabel = "Details")
    }

    @Test fun snackbarPlain() = compose.shoot("snackbar-plain", variant, Spacing.space3) {
        AppSnackbar("Storage is full. Older listening cache was cleared to keep playing.")
    }

    @Test fun dialogOneAction() = compose.shoot("dialog-locked", variant, Spacing.space6) {
        DialogCard(
            title = "This PDF is locked",
            message = "This PDF is locked with a password. Unlock it in another app, then add it again.",
            confirmLabel = "OK",
            onConfirm = {},
            onDismiss = {},
            icon = AppIcon.Lock,
        )
    }

    @Test fun dialogDestructive() = compose.shoot("dialog-remove", variant, Spacing.space6) {
        DialogCard(
            title = "Remove \"The Quiet Engine\"?",
            message = "This removes the book, your place in it and its listening cache from this phone, " +
                "and frees 46 MB. The original file stays where it was.",
            confirmLabel = "Remove",
            onConfirm = {},
            onDismiss = {},
            icon = AppIcon.Delete,
            dismissLabel = "Cancel",
            destructive = true,
        )
    }

    @Test fun sheet() = compose.shoot("sheet", variant, 0.dp) {
        SheetSurface(
            title = "Sleep timer",
            closeLabel = "Close",
            onClose = {},
            supporting = "Stops at the end of a sentence with a 2 s fade. Your place is saved.",
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.space2)) {
                OutlineButton("15 min", {})
                OutlineButton("30 min", {})
                OutlineButton("End of chapter", {})
            }
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ShotVariant.entries.map { arrayOf(it) }
    }
}
