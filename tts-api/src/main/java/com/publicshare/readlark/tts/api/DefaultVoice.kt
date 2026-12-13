// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

/**
 * F05's default voice (ARCHITECTURE §11.3): the listener's explicit choice always wins; until there
 * is one, the best-sounding voice that is Live at 1.0x on this phone, in ladder order. A voice not
 * measured yet counts as Live at 1.0x (F04 "benchmark missing"), and the phone's voice, the last
 * rung, is always there. Passing a slow voice over is not a fall-back: no notice (§11.5).
 */
object DefaultVoice {
    /** F05: Live at 1.0x. */
    const val AT_TENTHS = 10

    /**
     * What [EngineRegistry.best] accepts. With [chosen] (a voice, as [EngineProvider.voice]) on the
     * ladder, every rung above it is passed over; it and those below it are taken in order, so its
     * own failure still falls back. Otherwise a rung is taken when [rCool] puts it Live at 1.0x.
     */
    fun accepting(
        chosen: String?,
        ladder: List<EngineProvider>,
        rCool: suspend (EngineProvider) -> Double?,
    ): suspend (EngineProvider) -> Boolean {
        val voices = ladder.map { it.voice }
        val at = chosen?.let(voices::indexOf) ?: -1
        return if (at >= 0) {
            { provider -> voices.indexOf(provider.voice) >= at }
        } else {
            { provider -> Tiers.tier(rCool(provider), AT_TENTHS) == Tier.LIVE }
        }
    }
}
