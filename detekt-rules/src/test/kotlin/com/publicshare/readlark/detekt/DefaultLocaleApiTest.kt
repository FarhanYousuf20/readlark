// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class DefaultLocaleApiTest {
    private fun findings(body: String) = DefaultLocaleApi().lint(
        """
        import java.util.Locale
        import java.text.*
        fun f(s: String, n: Double, locale: Locale): Any = $body
        """.trimIndent(),
    )

    @ParameterizedTest
    @ValueSource(strings = [
        "s.lowercase()",
        "s.uppercase()",
        "\"Ab\".lowercase()",
        "s.toLowerCase()",
        "s.toUpperCase()",
        "s.capitalize()",
        "String.format(\"%.2f\", n)",
        "java.lang.String.format(\"%d\", 1)",
        "\"%.2f\".format(n)",
        "NumberFormat.getInstance()",
        "NumberFormat.getPercentInstance()",
        "DateFormat.getDateInstance()",
        "BreakIterator.getSentenceInstance()",
        "Collator.getInstance()",
        "DecimalFormat(\"0.00\")",
        "SimpleDateFormat(\"yyyy\")",
        "Locale.getDefault()",
        // Audit BS-09
        "s?.lowercase()",
        "with(s) { uppercase() }",
        "DecimalFormat()",
        "java.text.DecimalFormat(\"0\")",
        "java.text.NumberFormat.getInstance()",
    ])
    fun `default-locale calls are reported`(code: String) {
        assertEquals(1, findings(code).size, code)
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "s.lowercase(Locale.ROOT)",
        "s.uppercase(Locale.ROOT)",
        "s.lowercase(locale)",
        "String.format(Locale.ROOT, \"%.2f\", n)",
        "\"%.2f\".format(Locale.US, n)",
        "NumberFormat.getInstance(Locale.ROOT)",
        "BreakIterator.getSentenceInstance(Locale.ROOT)",
        "DecimalFormat(\"0.00\", DecimalFormatSymbols.getInstance(Locale.ROOT))",
        "s.lowercaseChar()",
        "s.length",
        "Locale.ROOT",
        "s?.lowercase(Locale.ROOT)",
        "with(s) { lowercase(Locale.ROOT) }",
        "java.text.NumberFormat.getInstance(Locale.ROOT)",
    ])
    fun `explicit-locale and unrelated calls are not reported`(code: String) {
        assertEquals(0, findings(code).size, code)
    }
}
