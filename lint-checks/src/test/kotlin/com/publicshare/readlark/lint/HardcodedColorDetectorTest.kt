// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue

class HardcodedColorDetectorTest : LintDetectorTest() {
    override fun getDetector(): Detector = HardcodedColorDetector()
    override fun getIssues(): List<Issue> = listOf(HardcodedColorDetector.ISSUE)

    /** The two Compose Color factories, as in androidx.compose.ui.graphics (ColorKt). */
    private val composeColor: TestFile = kotlin(
        """
        @file:JvmName("ColorKt")
        package androidx.compose.ui.graphics
        @JvmInline value class Color(val value: ULong)
        fun Color(color: Long): Color = TODO()
        fun Color(red: Int, green: Int, blue: Int, alpha: Int = 0xFF): Color = TODO()
        """,
    ).indented()

    fun testHexColourInAScreenIsAnError() {
        lint().files(
            composeColor,
            kotlin(
                """
                package com.publicshare.readlark.ui.library
                import androidx.compose.ui.graphics.Color
                val accent = Color(0xFF0E5C66)
                val rgb = Color(7, 26, 29)
                """,
            ).indented(),
        ).run().expectErrorCount(2).expectContains("Hard-coded colour: use a theme colour")
    }

    fun testAndroidGraphicsColorLiteralsAreErrors() {
        lint().files(
            kotlin(
                """
                package com.publicshare.readlark.playback
                import android.graphics.Color
                val a = Color.parseColor("#0E5C66")
                val b = Color.rgb(14, 92, 102)
                val c = Color.argb(255, 14, 92, 102)
                """,
            ).indented(),
        ).run().expectErrorCount(3)
    }

    fun testLiteralsInsideTheThemePackageAreAllowed() {
        lint().files(
            composeColor,
            kotlin(
                """
                package com.publicshare.readlark.ui.theme
                import androidx.compose.ui.graphics.Color
                val Primary = Color(0xFF0E5C66)
                """,
            ).indented(),
        ).run().expectClean()
    }

    fun testColoursFromVariablesAreAllowed() {
        lint().files(
            composeColor,
            kotlin(
                """
                package com.publicshare.readlark.ui.library
                import androidx.compose.ui.graphics.Color
                fun copy(c: Long, r: Int, g: Int, b: Int) = listOf(Color(c), Color(r, g, b), Color(r, g, b, 128))
                """,
            ).indented(),
        ).run().expectClean()
    }

    fun testConstValColourInAScreenIsAnError() {
        lint().files(
            composeColor,
            kotlin(
                """
                package com.publicshare.readlark.ui.library
                import androidx.compose.ui.graphics.Color
                private const val ACCENT = 0xFF0E5C66
                val accent = Color(ACCENT)
                """,
            ).indented(),
        ).run().expectErrorCount(1)
    }

    fun testAnUnrelatedFunctionNamedColorIsIgnored() {
        lint().files(
            kotlin(
                """
                package com.publicshare.readlark.ui.library
                fun Color(x: Long) = x
                val y = Color(0xFF0E5C66)
                """,
            ).indented(),
        ).run().expectClean()
    }
}
