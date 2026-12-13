// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.ui.screens.voices.VoiceAvailability
import com.publicshare.readlark.ui.screens.voices.VoiceKind
import com.publicshare.readlark.ui.screens.voices.VoiceOption
import com.publicshare.readlark.ui.screens.voices.VoiceTier
import com.publicshare.readlark.ui.screens.voices.VoicesUiState

private const val NATURAL_MB = 351
private const val LIGHTER_MB = 87
private const val LIVE_LIMIT = 1.4f

private val phone = VoiceOption(VoiceKind.Phone, VoiceAvailability.Installed, tier = VoiceTier.AnySpeed)
private val natural =
    VoiceOption(VoiceKind.Natural, VoiceAvailability.Installed, NATURAL_MB, VoiceTier.LiveUpTo(LIVE_LIMIT))
private val lighter = VoiceOption(VoiceKind.NaturalLighter, VoiceAvailability.NotInstalled, LIGHTER_MB)

/** VO1-installed: Natural installed and chosen, live up to 1.4x; the lighter voice to download. */
internal val voicesInstalled = VoicesUiState(listOf(natural, lighter, phone), VoiceKind.Natural, NATURAL_MB)

/** VO1-unsupported: E-DL-05, the phone voice only. */
internal val voicesUnsupported = VoicesUiState(
    listOf(phone, natural.copy(availability = VoiceAvailability.Unsupported, tier = null)),
    VoiceKind.Phone,
)

/** F05 first run: the phone voice chosen, Natural with its size and Download. */
internal val voicesPhoneOnly = VoicesUiState(
    listOf(phone, natural.copy(availability = VoiceAvailability.NotInstalled, tier = null)),
    VoiceKind.Phone,
)

/** F05 installed, prepare-ahead only: a warning tag, not made default. */
internal val voicesAheadOnly = VoicesUiState(
    listOf(natural.copy(tier = VoiceTier.AheadOnly), phone),
    VoiceKind.Phone,
    NATURAL_MB,
)

/** F05 engine fell back (E-TTS-01): the Natural card says so, with Try again. */
internal val voicesFailed = VoicesUiState(
    listOf(natural.copy(availability = VoiceAvailability.Failed, tier = null), phone),
    VoiceKind.Phone,
    NATURAL_MB,
)
