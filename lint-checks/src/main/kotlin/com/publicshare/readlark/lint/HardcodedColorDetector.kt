// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.ConstantEvaluator
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression

/**
 * Colours come only from the theme (design/ACCESSIBILITY.md "Colour and theme", P1-03). Outside the
 * theme package, a colour built only from constants is an error: `Color(0xFF0E5C66)`, `Color(7, 26, 29)`,
 * `android.graphics.Color.parseColor("#0E5C66")`, `Color.rgb(...)`, `Color.argb(...)`.
 */
class HardcodedColorDetector : Detector(), SourceCodeScanner {

    override fun getApplicableMethodNames(): List<String> = listOf("Color", "parseColor", "rgb", "argb", "valueOf")

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        if (isColorFactory(method) && !inThemePackage(context) && allConstant(context, node)) {
            context.report(
                ISSUE, node, context.getLocation(node),
                "Hard-coded colour: use a theme colour (`MaterialTheme.colorScheme` or `AppTheme.extended`). " +
                    "Colour values belong only in `$THEME_PACKAGE`.",
            )
        }
    }

    private fun isColorFactory(method: PsiMethod): Boolean = when (method.containingClass?.qualifiedName) {
        COMPOSE_COLOR_FILE -> method.name == "Color"
        ANDROID_COLOR -> method.name in setOf("parseColor", "rgb", "argb", "valueOf")
        else -> false
    }

    /**
     * Every argument a compile-time constant (literal, "#hex" string, const val): a colour value
     * written in this file. Order-independent, so named and reordered arguments behave the same.
     */
    private fun allConstant(context: JavaContext, node: UCallExpression): Boolean {
        val args = node.valueArguments
        return args.isNotEmpty() && args.all { ConstantEvaluator.evaluate(context, it) != null }
    }

    private fun inThemePackage(context: JavaContext): Boolean {
        val pkg = context.uastFile?.packageName ?: return false
        return pkg == THEME_PACKAGE || pkg.startsWith("$THEME_PACKAGE.")
    }

    companion object {
        const val THEME_PACKAGE = "com.publicshare.readlark.ui.theme"
        private const val COMPOSE_COLOR_FILE = "androidx.compose.ui.graphics.ColorKt"
        private const val ANDROID_COLOR = "android.graphics.Color"

        @JvmField
        val ISSUE: Issue = Issue.create(
            id = "HardcodedColor",
            briefDescription = "Hard-coded colour outside the theme",
            explanation = "Every colour must come from the Tide tokens through the theme, so contrast stays " +
                "checked and dark theme works (design/ACCESSIBILITY.md). Add a token to tokens.json and " +
                "Theme.kt instead of writing a colour value in a screen.",
            category = Category.CORRECTNESS,
            priority = 8,
            severity = Severity.ERROR,
            implementation = Implementation(HardcodedColorDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
