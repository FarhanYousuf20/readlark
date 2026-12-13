// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import kotlin.math.ceil

/** Why a transfer from one mirror ended without a whole, verified file. */
enum class Outcome {
    /** The host or the network failed the request (a 404, a reset, a refused range). */
    FAILED,

    /** No progress for [DownloadPolicy.STALL_MS] while it was running (A4 §2). */
    STALLED,

    /** The file arrived but failed the SHA-256 or size check (A5 T-03). */
    DAMAGED,
}

/** What a failed download shows (F05, the E-DL rows of the error catalogue). */
sealed interface DownloadError {
    /** E-DL-01: "You need about {n} MB free to download this voice." */
    data class NoSpace(val neededMb: Long) : DownloadError

    /** E-DL-03 after the last mirror: the last file was damaged. */
    data object Damaged : DownloadError

    /** E-DL-04: every mirror failed. */
    data object AllFailed : DownloadError
}

/** The next step after an [Outcome]. */
sealed interface Next {
    /** Try [mirror] again (or the next one) after [afterMs]; [attempt] counts tries on that mirror, from 0. */
    data class Retry(val mirror: Int, val attempt: Int, val afterMs: Long) : Next

    data class GiveUp(val error: DownloadError) : Next
}

/**
 * The download contract's numbers (A4 §2, F05), in one place: the space check, retries per mirror
 * with backoff, the stall rule and mirror order. Pure, so U26 tests it as a table.
 */
object DownloadPolicy {
    /** Sizes are shown in decimal megabytes, as the store and the manifest give them (295 MB). */
    const val MB = 1_000_000L

    /** A4 §2: the download lands outside internal storage first, then is copied in (peak 2.1×). */
    const val SPACE_FACTOR = 2.1

    /** A4 §2: headroom on top. */
    const val HEADROOM_BYTES = 200 * MB

    /** A4 §2: after the first try, retries on one mirror wait 5 s, 30 s, then 2 min. */
    val BACKOFF_MS = listOf(5_000L, 30_000L, 120_000L)

    /** A4 §2: no progress for 120 s while running is a stall: on to the next mirror. */
    const val STALL_MS = 120_000L

    /** Free bytes a download of [bytes] needs before it may start. */
    fun spaceNeeded(bytes: Long): Long = ceil(SPACE_FACTOR * bytes).toLong() + HEADROOM_BYTES

    /** E-DL-01's {n}: the space needed, in MB, rounded up. */
    fun neededMb(bytes: Long): Long = (spaceNeeded(bytes) + MB - 1) / MB

    /** Null when there is room; otherwise E-DL-01, and no download starts (F05-AT05). */
    fun spaceCheck(freeBytes: Long, bytes: Long): DownloadError.NoSpace? =
        if (freeBytes >= spaceNeeded(bytes)) null else DownloadError.NoSpace(neededMb(bytes))

    /**
     * After [outcome] on [mirror] (try [attempt], from 0) of [mirrors]: a host failure is retried on
     * the same mirror with [BACKOFF_MS]; a stall, a damaged file, or a host that failed every retry
     * moves to the next mirror at once. After the last mirror: E-DL-03 if the last file was damaged,
     * else E-DL-04.
     */
    fun next(mirror: Int, attempt: Int, outcome: Outcome, mirrors: Int): Next = when {
        outcome == Outcome.FAILED && attempt < BACKOFF_MS.size -> Next.Retry(mirror, attempt + 1, BACKOFF_MS[attempt])
        mirror + 1 < mirrors -> Next.Retry(mirror + 1, 0, 0)
        outcome == Outcome.DAMAGED -> Next.GiveUp(DownloadError.Damaged)
        else -> Next.GiveUp(DownloadError.AllFailed)
    }
}
