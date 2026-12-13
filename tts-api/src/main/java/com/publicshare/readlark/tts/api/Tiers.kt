// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlin.math.ceil

/** Where a speed sits for a voice on this phone (ARCHITECTURE §11.3, F04). */
enum class Tier { LIVE, AHEAD, UNAVAILABLE }

/**
 * Capability tiers (§11.3, F04). For a voice measured at [rCool] (rendered seconds per wall second,
 * cool), a render band and a user speed: C = speed / band, ρ = R_hot / C with R_hot = 0.7 × R_cool.
 * Live if ρ ≥ 1, Prepares ahead if 0.5 ≤ ρ < 1, Unavailable below. Speeds are integer tenths
 * (A3), never compared as floats. A voice not yet measured is Live only up to 1.0x (F04 "benchmark
 * missing"), so the slider never promises Live that was not measured (I8).
 */
object Tiers {
    /** [A, E1] R_hot = HOT_FACTOR × R_cool: about 30 % lost to sustained throttling (§5.1). */
    const val HOT_FACTOR = 0.7

    /** [A, E1] ρ at or above this is Live. */
    const val LIVE_RHO = 1.0

    /** [A, E1] ρ below this is Unavailable. */
    const val AHEAD_RHO = 0.5

    /** F04: 0.5x to 3.0x in 0.1 steps. */
    const val MIN_TENTHS = 5
    const val MAX_TENTHS = 30

    /** Live without measuring: up to 1.0x (F04 "benchmark missing"). */
    const val UNMEASURED_LIVE_TENTHS = 10

    fun tier(rCool: Double?, speedTenths: Int, bandTenths: Int = RenderBands.bandFor(speedTenths)): Tier {
        if (rCool == null) return if (speedTenths <= UNMEASURED_LIVE_TENTHS) Tier.LIVE else Tier.AHEAD
        val c = speedTenths.toDouble() / bandTenths
        val rho = HOT_FACTOR * rCool / c
        return when {
            rho >= LIVE_RHO -> Tier.LIVE
            rho >= AHEAD_RHO -> Tier.AHEAD
            else -> Tier.UNAVAILABLE
        }
    }

    /** The highest 0.1 step that is Live ("live up to 1.4x"); null if none is. */
    fun liveLimitTenths(rCool: Double?): Int? =
        (MIN_TENTHS..MAX_TENTHS).lastOrNull { tier(rCool, it) == Tier.LIVE }

    /** Where the slider stops: the highest step that is not Unavailable (F04). */
    fun maxOfferedTenths(rCool: Double?): Int =
        (MIN_TENTHS..MAX_TENTHS).lastOrNull { tier(rCool, it) != Tier.UNAVAILABLE } ?: MIN_TENTHS

    /**
     * §5.1 / F04 expected wait before [remainingAudioS] of rendered audio plays without a pause:
     * D = A × (1/R − 1/C), with R the rate now; 0 when the voice keeps up.
     */
    fun waitSeconds(
        remainingAudioS: Double,
        r: Double,
        speedTenths: Int,
        bandTenths: Int = RenderBands.bandFor(speedTenths),
    ): Int {
        val c = speedTenths.toDouble() / bandTenths
        if (r <= 0 || r >= c) return 0
        return ceil(remainingAudioS * (1 / r - 1 / c)).toInt()
    }
}

/**
 * Render bands (ARCHITECTURE §6.1): the speed audio is made at. The player's time-stretch covers
 * the rest: player speed = user speed / band. v1 has the 1.0 band only; v1.1 adds 1.5 for speeds
 * of 1.25x and up [A].
 */
object RenderBands {
    const val V1_1_FAST_BAND = 15

    /** [A] §6.1: from this speed the 1.5 band is used, where it exists. */
    const val FAST_FROM_TENTHS = 13 // 1.25x rounded up to the next 0.1 step

    /** The bands this release renders at, in tenths. */
    val available: List<Int> = V1_RENDER_BANDS.map { Math.round(it * TENTHS_PER_X) }

    private const val TENTHS_PER_X = 10

    fun bandFor(speedTenths: Int, bands: List<Int> = available): Int =
        if (speedTenths >= FAST_FROM_TENTHS && V1_1_FAST_BAND in bands) V1_1_FAST_BAND else bands.min()

    /** The player's speed for [speedTenths] played from audio made at [bandTenths]. */
    fun playerSpeed(speedTenths: Int, bandTenths: Int): Float = speedTenths.toFloat() / bandTenths

    /**
     * §6.2: a change from [fromTenths] to [toTenths] that stays in its band is a player speed change
     * only (no new audio); crossing bands needs the next sentence made in the new band.
     */
    fun sameBand(fromTenths: Int, toTenths: Int, bands: List<Int> = available): Boolean =
        bandFor(fromTenths, bands) == bandFor(toTenths, bands)
}
