// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.lint

import com.android.tools.lint.client.api.UElementHandler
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
import org.jetbrains.uast.UCallableReferenceExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.getParentOfType

/**
 * I5 (ARCHITECTURE §18, F03-AT08): there is never an automatic `play()`. On any Media3 `Player`,
 * `play()`, `setPlayWhenReady(true)` and `playWhenReady = true` are errors unless the function they
 * are in (lambdas included) is marked `@UserCommand`: a handler of the listener's own tap or button.
 */
class AutoPlayDetector : Detector(), SourceCodeScanner {
    /** Kotlin's `playWhenReady = true` reaches lint as a call of the setter, so calls cover it. */
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java, UCallableReferenceExpression::class.java)

    override fun createUastHandler(context: JavaContext): UElementHandler = object : UElementHandler() {
        override fun visitCallExpression(node: UCallExpression) {
            val method = node.resolve() ?: return
            val starts = when (method.name) {
                "play" -> node.valueArgumentCount == 0
                // Anything but a plain `false` may start playback: a variable too (audit BS-05).
                "setPlayWhenReady" -> !isFalse(context, node.valueArguments.firstOrNull())
                else -> false
            }
            if (starts && onPlayer(context, method)) check(context, node)
        }

        /** `player::play` handed to someone else plays later, outside any user command (BS-05). */
        override fun visitCallableReferenceExpression(node: UCallableReferenceExpression) {
            val method = node.resolve() as? PsiMethod ?: return
            val starts = method.name == "setPlayWhenReady" ||
                method.name == "play" && method.parameterList.parametersCount == 0
            if (starts && onPlayer(context, method)) check(context, node)
        }
    }

    private fun onPlayer(context: JavaContext, method: PsiMethod): Boolean {
        val owner = method.containingClass ?: return false
        return context.evaluator.inheritsFrom(owner, PLAYER, false)
    }

    private fun isFalse(context: JavaContext, value: UExpression?): Boolean =
        value != null && ConstantEvaluator.evaluate(context, value) == false

    private fun check(context: JavaContext, node: UElement) {
        val function = node.getParentOfType<UMethod>(UMethod::class.java)
        if (function?.findAnnotation(USER_COMMAND) != null) return
        context.report(
            ISSUE, node, context.getLocation(node),
            "Automatic playback (I5): start playback only in a function marked `@UserCommand`, " +
                "the handler of the listener's own tap or button.",
        )
    }

    companion object {
        private const val PLAYER = "androidx.media3.common.Player"
        const val USER_COMMAND = "com.publicshare.readlark.playback.UserCommand"

        @JvmField
        val ISSUE: Issue = Issue.create(
            id = "AutoPlay",
            briefDescription = "Playback started outside a user command",
            explanation = "I5: the app never starts audio by itself (Android 17 blocks background audio " +
                "starts, and listeners must never be surprised by sound). Only a handler of the " +
                "listener's own command, marked `@UserCommand`, may call `play()` or set " +
                "`playWhenReady = true`.",
            category = Category.CORRECTNESS,
            priority = 10,
            severity = Severity.ERROR,
            implementation = Implementation(AutoPlayDetector::class.java, Scope.JAVA_FILE_SCOPE),
        )
    }
}
