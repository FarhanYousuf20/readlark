// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.flow.flowOf
import android.os.SystemClock
import com.publicshare.readlark.text.SpeechUnit
import com.publicshare.readlark.tts.api.Synthesizer
import kotlinx.coroutines.flow.Flow

/** What playback needs to know about a book. No file path or text leaves this interface for logs. */
/** A book as playback sees it; [scanOnly] (E-IMP-04, F03 "Scan-only document") is never loaded. */
data class BookInfo(
    val docSha: String,
    val title: String,
    val pageCount: Int,
    val speedTenths: Int = DEFAULT_SPEED,
    val scanOnly: Boolean = false,
)

/** F04: 1.0x unless the book or the app default says otherwise. */
const val DEFAULT_SPEED = 10

/**
 * What playback asks of the app (implemented in `:app`, which owns the library, the extracted text
 * and the voices). Playback never reads the library database or a PDF itself (A2).
 */
interface PlaybackHost {
    /** The sleep timer's monotonic clock in ms (F08): `elapsedRealtime`, which a debug build can move (UF9). */
    val timerClock: () -> Long get() = SystemClock::elapsedRealtime

    /** Heat, charging and battery saver (§12): the thermal ladder and the whole-chapter fill. */
    val conditions: Flow<DeviceConditions> get() = flowOf(DeviceConditions())

    /**
     * F10's private ring log. Values are numbers, booleans, enums or short lowercase tokens; never a
     * title, a file name or text (the log redacts anything else). Documents as 8 hex characters.
     */
    fun log(event: String, vararg props: Pair<String, Any?>) = Unit

    /** F10: [seconds] more of audio actually heard (the donation card shows from 10 hours). */
    fun listened(seconds: Long) = Unit

    /** The book, or null if it is not in the library. */
    suspend fun book(docSha: String): BookInfo?

    /**
     * The units of [part] (pages `10 × part` to `10 × part + 9`, §4.3), waiting until those pages and
     * the pages around them are extracted. For the part playback starts or seeks to ([first]),
     * extraction is re-ordered to do those pages first (F03); later parts just wait their turn.
     */
    suspend fun part(docSha: String, part: Int, first: Boolean = false): List<SpeechUnit>

    suspend fun savedPlace(docSha: String): SavedPlace?

    /** F03 position saving; [progressPermille] is how far through the book, for the Library row. */
    suspend fun save(docSha: String, place: SavedPlace, progressPermille: Int)

    /** The voice to read with (the engine ladder, §11.1); null when the phone has none (E-TTS-03). */
    suspend fun voice(): Synthesizer?

    /** The book listened to most recently, for media resumption (§9); null if none. */
    suspend fun lastListened(): String?

    /** F03 "Hide title on lock screen". */
    val hideTitle: Flow<Boolean>

    /** The letter cover as a PNG for media surfaces (SY1 to SY3); never shown while the title is hidden. */
    suspend fun cover(title: String): ByteArray?

    /** The media notification's small icon (a drawable in the app). */
    val notificationIcon: Int
}
