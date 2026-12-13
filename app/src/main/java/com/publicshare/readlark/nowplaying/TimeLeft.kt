// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.nowplaying

import androidx.compose.runtime.Composable
import android.content.res.Resources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.publicshare.readlark.R

/**
 * PL1: the minutes left as the mini player shows them. Above one hour they round to the nearest
 * 5 minutes, so the line does not tick every minute; below, at least 1.
 */
fun shownMinutesLeft(minutes: Int): Int =
    if (minutes > MINUTES_PER_HOUR) (minutes + ROUND_TO / 2) / ROUND_TO * ROUND_TO else maxOf(minutes, 1)

/** "2 h 10 min left", "2 h left" or "45 min left". */
@Composable
fun timeLeftText(minutes: Int): String = timeLeftText(LocalContext.current.resources, minutes)

/** The same words outside composition (the mini player's source). */
fun timeLeftText(resources: Resources, minutes: Int): String {
    val shown = shownMinutesLeft(minutes)
    val hours = shown / MINUTES_PER_HOUR
    val rest = shown % MINUTES_PER_HOUR
    return when {
        hours == 0 -> resources.getString(R.string.time_left_minutes, rest)
        rest == 0 -> resources.getString(R.string.time_left_whole_hours, hours)
        else -> resources.getString(R.string.time_left_hours, hours, rest)
    }
}

/** PL1's second line while a book is loaded: "Page 128 · 2 h 10 min left". */
@Composable
fun miniPlayerMeta(page: Int, minutesLeft: Int): String =
    stringResource(R.string.mini_player_meta, page, timeLeftText(minutesLeft))

private const val MINUTES_PER_HOUR = 60
private const val ROUND_TO = 5
