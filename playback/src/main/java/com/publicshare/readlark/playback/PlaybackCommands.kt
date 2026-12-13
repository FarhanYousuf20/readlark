// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * The app's own session commands (A2: the UI talks to playback only through the media session).
 * Only Readlark's own controllers get them (A5 T-05, AT-08): another app can play, pause and seek,
 * but no command of another app can open a book or change a setting. No command takes a path or URI.
 */
object PlaybackCommands {
    private const val PREFIX = "com.publicshare.readlark.playback."

    /** Load a library book by its docSha (paused, at its saved place). Result extras: [RESULT]. */
    const val LOAD = PREFIX + "LOAD"
    const val SEEK_UNIT = PREFIX + "SEEK_UNIT"
    const val PREVIOUS_SENTENCE = PREFIX + "PREVIOUS_SENTENCE"
    const val NEXT_SENTENCE = PREFIX + "NEXT_SENTENCE"
    const val PREVIOUS_PARAGRAPH = PREFIX + "PREVIOUS_PARAGRAPH"
    const val NEXT_PARAGRAPH = PREFIX + "NEXT_PARAGRAPH"
    const val UNLOAD = PREFIX + "UNLOAD"

    /** F03 Ended: "Start {title} again from the beginning?" confirmed: back to page 1, paused. */
    const val RESTART = PREFIX + "RESTART"

    /** The listener chose another voice (F05, F11 Switch): it takes over at the next sentence. */
    const val SWITCH_VOICE = PREFIX + "SWITCH_VOICE"

    /** F08 sleep timer: [ARG_MINUTES] of listening, or without it the end of the current chapter. */
    const val TIMER_SET = PREFIX + "TIMER_SET"

    /** F08 +5 / +15 min ([ARG_MINUTES]). */
    const val TIMER_EXTEND = PREFIX + "TIMER_EXTEND"
    const val TIMER_OFF = PREFIX + "TIMER_OFF"

    /** Sent to the app's controllers: E-TTS-04. */
    const val EVENT_SENTENCE_SKIPPED = PREFIX + "EVENT_SENTENCE_SKIPPED"

    /** E-STO-01: older cache was cleared to keep playing. */
    const val EVENT_STORAGE_EVICTED = PREFIX + "EVENT_STORAGE_EVICTED"

    /** E-STO-02: out of space; playback paused at a sentence end. */
    const val EVENT_STORAGE_FULL = PREFIX + "EVENT_STORAGE_FULL"

    fun eventOf(event: PlaybackEvent): String = when (event) {
        PlaybackEvent.SENTENCE_SKIPPED -> EVENT_SENTENCE_SKIPPED
        PlaybackEvent.STORAGE_EVICTED -> EVENT_STORAGE_EVICTED
        PlaybackEvent.STORAGE_FULL -> EVENT_STORAGE_FULL
    }

    const val ARG_DOC = "docSha"
    const val ARG_UNIT = "unit"
    const val ARG_PAGE = "page"
    const val ARG_CHAR = "char"
    const val ARG_MINUTES = "minutes"
    const val RESULT = "result"

    /** Session extras: the book and unit being read ([NowReading]). */
    const val EXTRA_DOC = "nowDoc"
    const val EXTRA_UNIT = "nowUnit"
    const val EXTRA_PAGE = "nowPage"
    const val EXTRA_CHAR = "nowChar"
    const val EXTRA_MINUTES_LEFT = "nowMinutesLeft"

    /** The voice's measured R_cool (§11.3), absent until measured. */
    const val EXTRA_RATE = "nowRate"

    /** The engine reading the book (`kokoro-gpu`, `system:<package>`…): never book data. */
    const val EXTRA_VOICE = "nowVoice"

    /** PL6 "Preparing audio, about {s} seconds", absent when not waiting. */
    const val EXTRA_WAIT_S = "nowWaitSeconds"

    /** F08: the timer's preset minutes, or [TIMER_CHAPTER] for End of chapter; absent when off. */
    const val EXTRA_TIMER_MINUTES = "timerMinutes"
    const val EXTRA_TIMER_LEFT_S = "timerLeftSeconds"
    const val EXTRA_TIMER_CHAPTER = "timerChapter"
    const val TIMER_CHAPTER = -1

    /** E-PLY-03: the phone is too hot and synthesis is stopped (§12); absent otherwise. */
    const val EXTRA_COOLING = "cooling"

    val own: List<SessionCommand> =
        listOf(
            LOAD, SEEK_UNIT, PREVIOUS_SENTENCE, NEXT_SENTENCE, PREVIOUS_PARAGRAPH, NEXT_PARAGRAPH, UNLOAD, RESTART,
            TIMER_SET, TIMER_EXTEND, TIMER_OFF, SWITCH_VOICE,
        ).map { SessionCommand(it, Bundle.EMPTY) }

    /** The moves behind the navigation commands. */
    val moves: Map<String, Move> = mapOf(
        PREVIOUS_SENTENCE to Move.PREVIOUS_SENTENCE,
        NEXT_SENTENCE to Move.NEXT_SENTENCE,
        PREVIOUS_PARAGRAPH to Move.PREVIOUS_PARAGRAPH,
        NEXT_PARAGRAPH to Move.NEXT_PARAGRAPH,
    )

    /** Loads [docSha]; with [place], at that sentence (F07 tap to read), else at its saved place. */
    fun load(docSha: String, place: SavedPlace? = null) = SessionCommand(LOAD, Bundle.EMPTY) to Bundle().apply {
        putString(ARG_DOC, docSha)
        place?.let {
            putInt(ARG_PAGE, it.page)
            putInt(ARG_CHAR, it.charOffset)
        }
    }

    /** F08: [minutes] of listening, or with null the end of the current chapter. */
    fun timer(minutes: Int?) = SessionCommand(TIMER_SET, Bundle.EMPTY) to Bundle().apply {
        minutes?.let { putInt(ARG_MINUTES, it) }
    }

    fun extendTimer(minutes: Int) =
        SessionCommand(TIMER_EXTEND, Bundle.EMPTY) to Bundle().apply { putInt(ARG_MINUTES, minutes) }

    fun timerOff() = SessionCommand(TIMER_OFF, Bundle.EMPTY) to Bundle.EMPTY

    /** The timer into the session extras; nothing when it is off. */
    fun putTimer(extras: Bundle, timer: TimerNow) {
        when (val mode = timer.mode) {
            TimerMode.Off -> Unit
            is TimerMode.Duration -> {
                extras.putInt(EXTRA_TIMER_MINUTES, mode.minutes)
                extras.putInt(EXTRA_TIMER_LEFT_S, timer.secondsLeft)
            }
            is TimerMode.EndOfChapter -> {
                extras.putInt(EXTRA_TIMER_MINUTES, TIMER_CHAPTER)
                extras.putInt(EXTRA_TIMER_CHAPTER, mode.chapter)
            }
        }
    }

    fun seekUnit(unit: Int) = SessionCommand(SEEK_UNIT, Bundle.EMPTY) to Bundle().apply { putInt(ARG_UNIT, unit) }
}
