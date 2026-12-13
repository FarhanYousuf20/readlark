// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.theme

import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/** design/tokens/tokens.json, read for tests. The path comes from app/build.gradle.kts. */
object DesignTokens {
    val json: JSONObject by lazy { JSONObject(File(prop("readlark.tokensJson")).readText()) }
    val fontsDir: File get() = File(prop("readlark.designFonts"))

    private fun prop(name: String): String =
        System.getProperty(name) ?: error("$name is not set; run through Gradle (app/build.gradle.kts sets it)")

    /** token name -> (light ARGB, dark ARGB) */
    val colors: Map<String, Pair<Int, Int>> by lazy {
        val arr = json.getJSONObject("color").getJSONArray("tokens")
        (0 until arr.length()).associate { i ->
            val t = arr.getJSONObject(i)
            val v = t.getJSONObject("value")
            t.getString("name") to (parseColor(v.getString("light")) to parseColor(v.getString("dark")))
        }
    }

    fun list(section: String): List<JSONObject> {
        val arr = json.getJSONObject(section).getJSONArray("tokens")
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    val typeStyles: List<JSONObject> by lazy {
        val groups = json.getJSONObject("type").getJSONArray("groups")
        (0 until groups.length()).flatMap { g ->
            val styles = groups.getJSONObject(g).getJSONArray("styles")
            (0 until styles.length()).map { styles.getJSONObject(it) }
        }
    }

    fun px(value: String): Float = value.removeSuffix("px").toFloat()

    /** "#RRGGBB" or "rgba(r,g,b,a)" -> ARGB int. */
    fun parseColor(s: String): Int {
        val v = s.trim()
        if (v.startsWith("#") && v.length == 7) return (0xFF000000.toInt()) or v.substring(1).toInt(16)
        val m = Regex("""rgba\((\d+),\s*(\d+),\s*(\d+),\s*([0-9.]+)\)""").matchEntire(v)
            ?: error("unsupported colour in tokens.json: $s")
        val v4 = m.groupValues
        val alpha = (v4[4].toFloat() * 255).roundToInt()
        return (alpha shl 24) or (v4[1].toInt() shl 16) or (v4[2].toInt() shl 8) or v4[3].toInt()
    }

    fun hex(argb: Int) = "#%08X".format(java.util.Locale.ROOT, argb)
}
