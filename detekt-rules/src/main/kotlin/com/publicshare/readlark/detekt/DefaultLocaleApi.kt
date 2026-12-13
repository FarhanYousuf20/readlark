// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/**
 * Invariant I10 (docs/ARCHITECTURE.md §4): `:text` output must not depend on the default locale.
 * Every case, format and number call names its locale (Locale.ROOT, or Locale.US for a format).
 *
 * Works without type resolution, so it matches by name:
 * - `lowercase()`, `uppercase()`, `toLowerCase()`, `toUpperCase()`, `capitalize()`,
 *   `decapitalize()` with no arguments. Kotlin's `lowercase()` is in fact locale-invariant; it is
 *   banned anyway so every case call in `:text` states its locale (IMPLEMENTATION_PLAN P1-01).
 * - `String.format(...)` and `"literal".format(...)` whose first argument is not a `Locale`.
 * - Locale-sensitive factories with no locale argument: `NumberFormat.getInstance()` and its
 *   siblings, `DateFormat.get*Instance()`, `BreakIterator.get*Instance()`, `Collator.getInstance()`,
 *   `DecimalFormat("...")`, `SimpleDateFormat("...")`.
 * - `Locale.getDefault()`.
 */
class DefaultLocaleApi(config: Config = Config.empty) : Rule(config) {
    override val issue = Issue(
        id = "DefaultLocaleApi",
        severity = Severity.Defect,
        description = "Uses the device's default locale. In :text, pass Locale.ROOT (I10).",
        debt = Debt.FIVE_MINS,
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val reason = reasonFor(expression) ?: return
        report(CodeSmell(issue, Entity.from(expression), "$reason. Pass Locale.ROOT (I10, ARCHITECTURE §4)."))
    }

    private fun reasonFor(call: KtCallExpression): String? {
        val name = call.calleeExpression?.text ?: return null
        // `.` and `?.` alike (audit BS-09: `title?.lowercase()` was not caught).
        val receiver = (call.parent as? KtQualifiedExpression)
            ?.takeIf { it.selectorExpression == call }
            ?.receiverExpression
        return if (receiver == null) unqualifiedReason(call, name) else qualifiedReason(call, name, receiver)
    }

    // Audit BS-09: an implicit receiver (`with(s) { lowercase() }`) and the no-argument constructors too.
    private fun unqualifiedReason(call: KtCallExpression, name: String): String? = when {
        name in ONE_ARG_CONSTRUCTORS && call.valueArguments.size <= 1 ->
            "$name(pattern) uses the default locale's symbols"
        name in CASE_CALLS && call.valueArguments.isEmpty() -> "$name() without a locale"
        else -> null
    }

    private fun qualifiedReason(call: KtCallExpression, name: String, receiver: KtExpression): String? {
        if (receiver.text == JAVA_TEXT) return unqualifiedReason(call, name) // java.text.DecimalFormat("0")
        val receiverText = receiver.text.removePrefix("$JAVA_TEXT.") // java.text.NumberFormat as NumberFormat
        val noArgs = call.valueArguments.isEmpty()
        val isFormat = name == "format" && (receiverText in STRING_CLASS || receiver is KtStringTemplateExpression)
        return when {
            name in CASE_CALLS && noArgs -> "$name() without a locale"
            isFormat && !firstArgIsLocale(call) -> "String.format without a locale"
            name in LOCALE_FACTORIES[receiverText].orEmpty() && !anyArgIsLocale(call) ->
                "$receiverText.$name() without a locale"
            receiverText in LOCALE_CLASS && name == "getDefault" -> "Locale.getDefault()"
            else -> null
        }
    }

    /** String.format(locale, fmt, ...) and "fmt".format(locale, ...) both take the locale first. */
    private fun firstArgIsLocale(call: KtCallExpression): Boolean =
        looksLikeLocale(call.valueArguments.firstOrNull()?.getArgumentExpression()?.text.orEmpty())

    private fun anyArgIsLocale(call: KtCallExpression): Boolean =
        call.valueArguments.any { looksLikeLocale(it.getArgumentExpression()?.text.orEmpty()) }

    private fun looksLikeLocale(text: String): Boolean =
        text.startsWith("Locale.") || text.startsWith("java.util.Locale.") || text.contains("locale", ignoreCase = true)

    private companion object {
        const val JAVA_TEXT = "java.text"
        val CASE_CALLS = setOf(
            "lowercase", "uppercase", "toLowerCase", "toUpperCase", "capitalize", "decapitalize",
        )
        val STRING_CLASS = setOf("String", "java.lang.String")
        val LOCALE_CLASS = setOf("Locale", "java.util.Locale")
        val ONE_ARG_CONSTRUCTORS = setOf("DecimalFormat", "SimpleDateFormat")
        val LOCALE_FACTORIES: Map<String, Set<String>> = mapOf(
            "NumberFormat" to setOf(
                "getInstance", "getNumberInstance", "getIntegerInstance", "getPercentInstance",
                "getCurrencyInstance", "getCompactNumberInstance",
            ),
            "DateFormat" to setOf("getInstance", "getDateInstance", "getTimeInstance", "getDateTimeInstance"),
            "BreakIterator" to setOf(
                "getWordInstance", "getSentenceInstance", "getLineInstance", "getCharacterInstance",
            ),
            "Collator" to setOf("getInstance"),
            "DecimalFormatSymbols" to setOf("getInstance"),
        )
    }
}
