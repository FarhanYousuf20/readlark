// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.ui.screens.voices.DownloadState
import com.publicshare.readlark.ui.screens.voices.VoiceDownloadUiState
import com.publicshare.readlark.ui.screens.voices.VoiceTier

private const val SIZE_MB = 351
private const val DONE_MB = 144
private const val MINUTES_LEFT = 2
private const val NEEDED_MB = 940 // 2.1 × 351 + 200, rounded up (F05 space check)

/** VO2-downloading: 144 of 351 MB on Wi-Fi, about 2 minutes left. */
internal val downloading = VoiceDownloadUiState(DownloadState.Downloading(DONE_MB, MINUTES_LEFT), SIZE_MB)

/** VO2-wifi: E-DL-02, mobile data not allowed. */
internal val waitingForWifi = VoiceDownloadUiState(DownloadState.WaitingForWifi, SIZE_MB)

/** VO2-space: E-DL-01 with the 940 MB the space check needs. */
internal val noSpace = VoiceDownloadUiState(DownloadState.NotEnoughSpace(NEEDED_MB), SIZE_MB)

/** VO2-failed: E-DL-04. */
internal val downloadFailed = VoiceDownloadUiState(DownloadState.Failed, SIZE_MB)

/** F05 paused at 144 MB. */
internal val downloadPaused = VoiceDownloadUiState(DownloadState.Paused(DONE_MB), SIZE_MB)

/** F05 verifying ("Checking the file…"). */
internal val downloadVerifying = VoiceDownloadUiState(DownloadState.Verifying, SIZE_MB)

/** VO3-running: 60% through, about 6 seconds left. */
internal val testRunning = VoiceDownloadUiState(DownloadState.Testing(TEST_FRACTION, TEST_SECONDS_LEFT), SIZE_MB)

/** VO3-result: live up to 1.4x, offered as the default. */
internal val testLive = VoiceDownloadUiState(DownloadState.Ready(VoiceTier.LiveUpTo(LIVE_LIMIT)), SIZE_MB)

/** VO3 prepare-ahead only: installed, not made default, explained. */
internal val testAheadOnly = VoiceDownloadUiState(DownloadState.Ready(VoiceTier.AheadOnly), SIZE_MB)

/** VO3 phone hot: the test waits. */
internal val testCooling = VoiceDownloadUiState(DownloadState.CoolingDown, SIZE_MB)

/** VO3 while the voice's engine starts, before the 15 s (owner, 8 Dec 2026). */
internal val testStartingVoice = VoiceDownloadUiState(DownloadState.StartingVoice, SIZE_MB)

/** VO3 while a natural voice reads: the test waits for a pause (owner, 7 Dec 2026). */
internal val testWaitingToTest = VoiceDownloadUiState(DownloadState.WaitingToTest, SIZE_MB)

private const val TEST_FRACTION = 0.6f
private const val TEST_SECONDS_LEFT = 6
private const val LIVE_LIMIT = 1.4f

/** F05 E-DL-03 on a mirror that is not the last: the download goes on. */
internal val downloadDamaged =
    VoiceDownloadUiState(DownloadState.Downloading(DONE_MB, null, onWifi = true, damaged = true), SIZE_MB)
