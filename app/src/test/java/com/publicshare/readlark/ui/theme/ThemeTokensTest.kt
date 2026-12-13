// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.isUnspecified
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.File
import java.security.MessageDigest

/** P1-03 Done when: the theme matches design/tokens/tokens.json value for value. */
class ThemeTokensTest {

    @ParameterizedTest(name = "dark = {0}")
    @ValueSource(booleans = [false, true])
    fun `every colour token matches tokens json`(dark: Boolean) {
        val theme = ThemeTokens.colors(ThemeTokens.scheme(dark), ThemeTokens.extended(dark))
            .associate { it.name to it.color.toArgb() }
        val design = DesignTokens.colors.mapValues { (_, v) -> if (dark) v.second else v.first }
        assertEquals(design.keys, theme.keys, "token names: design vs theme")
        val wrong = design.filter { (k, v) -> theme[k] != v }
            .map { (k, v) -> "$k: design ${DesignTokens.hex(v)}, theme ${DesignTokens.hex(theme.getValue(k))}" }
        assertEquals(emptyList<String>(), wrong)
    }

    @ParameterizedTest(name = "dark = {0}")
    @ValueSource(booleans = [false, true])
    fun `material slots that share a token agree`(dark: Boolean) {
        ThemeTokens.colorAliases(ThemeTokens.scheme(dark)).forEach { (what, pair) ->
            assertEquals(pair.second.toArgb(), pair.first.toArgb(), what)
        }
    }

    @Test
    fun `every type style matches tokens json, in Manrope with tabular numerals`() {
        val design = DesignTokens.typeStyles.associateBy { it.getString("name") }
        val theme = ThemeTokens.type(AppTypography)
        assertEquals(design.keys, theme.map { it.name }.toSet())
        theme.forEach { t ->
            val d = design.getValue(t.name)
            assertEquals(DesignTokens.px(d.getString("fontSize")), t.style.fontSize.value, "${t.name} size")
            val lineHeight = DesignTokens.px(d.getString("lineHeight"))
            assertEquals(lineHeight, t.style.lineHeight.value, "${t.name} line height")
            assertEquals(FontWeight(d.getInt("fontWeight")), t.style.fontWeight, "${t.name} weight")
            val tracking = d.optString("letterSpacing", "")
            if (tracking.isEmpty()) {
                val untracked = t.style.letterSpacing.isUnspecified || t.style.letterSpacing.value == 0f
                assertTrue(untracked, "${t.name} untracked")
            } else {
                assertEquals(DesignTokens.px(tracking), t.style.letterSpacing.value, 1e-4f, "${t.name} tracking")
            }
            assertEquals(Manrope, t.style.fontFamily, "${t.name} family")
            assertEquals("tnum", t.style.fontFeatureSettings, "${t.name} tabular numerals")
        }
    }

    @Test
    fun `spacing radius and size tokens match tokens json`() {
        val spacing = pxTokens("spacing")
        assertEquals(spacing, ThemeTokens.spacing.associate { it.name to it.value.value })

        val radius = pxTokens("radius")
        val density = Density(1f)
        val box = Size(1000f, 1000f)
        ThemeTokens.radii(AppShapes).forEach { (name, shape) ->
            listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart).forEach { corner ->
                assertEquals(radius.getValue(name), corner.toPx(box, density), name)
            }
        }
        assertEquals(radius.getValue("radius-sheet"), ThemeTokens.radiusSheet.value.value)
        assertEquals(radius.getValue("radius-sm"), ThemeTokens.radiusSmall.value.value)
        // radius-full (999px) is drawn with CircleShape; the only radius without a Dp.
        val covered = ThemeTokens.radii(AppShapes).map { it.first }.toSet() +
            setOf("radius-sheet", "radius-sm", "radius-full")
        assertEquals(radius.keys, covered)

        val sizes = pxTokens("size")
        assertEquals(sizes, ThemeTokens.sizes.associate { it.name to it.value.value })
    }

    @Test
    fun `bundled fonts are the design's Manrope files, byte for byte`() {
        val design = DesignTokens.fontsDir.listFiles { f -> f.name.endsWith(".ttf") }!!.sortedBy { it.name }
        assertEquals(5, design.size)
        design.forEach { f ->
            val bundled = File("src/main/res/font/${f.name}")
            assertTrue(bundled.exists(), "missing ${bundled.path}")
            assertEquals(sha256(f), sha256(bundled), f.name)
        }
    }

    @Test
    fun `window background is paper in both themes`() {
        val (light, dark) = DesignTokens.colors.getValue("paper")
        assertEquals(DesignTokens.hex(light), xmlColor(COLORS, "paper"))
        assertEquals(DesignTokens.hex(dark), xmlColor("src/main/res/values-night/colors.xml", "paper"))
    }

    @Test
    fun `launcher icon colours are deep and coral`() {
        val light = { token: String -> DesignTokens.hex(DesignTokens.colors.getValue(token).first) }
        assertEquals(light("deep"), xmlColor(COLORS, "launcher_background"))
        assertEquals(light("coral"), xmlColor(COLORS, "launcher_foreground"))
    }

    private fun xmlColor(path: String, name: String): String {
        val m = Regex("""<color name="$name">#([0-9A-Fa-f]{6})</color>""").find(File(path).readText())
            ?: error("no colour $name in $path")
        return "#FF" + m.groupValues[1].uppercase(java.util.Locale.ROOT)
    }

    private fun pxTokens(section: String): Map<String, Float> =
        DesignTokens.list(section).associate { it.getString("name") to DesignTokens.px(it.getString("value")) }

    private fun sha256(f: File) =
        MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val COLORS = "src/main/res/values/colors.xml"
    }
}
