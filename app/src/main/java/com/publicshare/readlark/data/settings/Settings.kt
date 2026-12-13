// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.settings

import androidx.compose.runtime.Immutable

/** F09 Theme. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** F07: the PDF page, or the clean text view. */
enum class ReadingMode { PAGE, REFLOW }

/** F06 "Read footnotes": on reads them at the end of each page; off skips them. */
enum class Footnotes { END_OF_PAGE, SKIP }

/**
 * Every setting (A3, F09, F07, F06, F08, F11), with its default. Stored in DataStore, backed up and
 * restored with the library. Speeds are integer tenths (10 = 1.0x), never compared as floats.
 */
@Immutable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Null until chosen: the best Live voice from the benchmark, else the phone voice (F09). */
    val defaultVoiceId: String? = null,
    val speedTenths: Int = SPEED_DEFAULT,
    val skipSeconds: Int = SKIP_DEFAULT,
    /** F08: the last preset used, "15", "30", "45", "60" or [SLEEP_END_OF_CHAPTER]; never starts a timer. */
    val sleepLastPreset: String? = null,
    val readingMode: ReadingMode = ReadingMode.PAGE,
    val reflowFontSp: Int = FONT_DEFAULT,
    /** F09 "Download voices on mobile data" is the inverse: off by default, so Wi-Fi only. */
    val downloadsWifiOnly: Boolean = true,
    val listenedSecondsTotal: Long = 0,
    val donationCardDismissed: Boolean = false,
    /** F06 "Read footnotes", default on. */
    val footnotes: Footnotes = Footnotes.END_OF_PAGE,
    val hideTitleOnLockScreen: Boolean = false,
    /** F09: moves `library.db` out of the backup at the next start (P4-13). */
    val keepLibraryOutOfBackups: Boolean = false,
    /**
     * F11: set on leaving ON1 by either button or when a book first opens (owner, 6 Dec 2026); ON1
     * shows only before it.
     */
    val firstRunDone: Boolean = false,
    /** F11 ON2 "Not now": the natural voice offer never shows again (Voices still offers it). */
    val naturalVoiceOfferDismissed: Boolean = false,
) {
    /** The same settings with every number in its allowed range. */
    fun clamped(): Settings = copy(
        speedTenths = speedTenths.coerceIn(SPEED_MIN, SPEED_MAX),
        skipSeconds = if (skipSeconds in SKIP_CHOICES) skipSeconds else SKIP_DEFAULT,
        reflowFontSp = (reflowFontSp.coerceIn(FONT_MIN, FONT_MAX) / FONT_STEP) * FONT_STEP,
        listenedSecondsTotal = listenedSecondsTotal.coerceAtLeast(0),
        sleepLastPreset = sleepLastPreset?.takeIf { it in SLEEP_PRESETS },
    )

    companion object {
        const val SPEED_MIN = 5 // 0.5x (F09)
        const val SPEED_MAX = 30 // 3.0x
        const val SPEED_DEFAULT = 10
        val SKIP_CHOICES = setOf(10, 15, 30) // A3
        const val SKIP_DEFAULT = 30 // F03: back and forward 30 s
        const val FONT_MIN = 14 // F07: 14 to 32 sp in 2 sp steps, default 18
        const val FONT_MAX = 32
        const val FONT_STEP = 2
        const val FONT_DEFAULT = 18
        const val SLEEP_END_OF_CHAPTER = "END_OF_CHAPTER"
        val SLEEP_PRESETS = setOf("15", "30", "45", "60", SLEEP_END_OF_CHAPTER)
    }
}
