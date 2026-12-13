// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.library

import android.os.Process
import android.os.SystemClock
import com.publicshare.readlark.Links
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.nowplaying.NowPlayingSource
import com.publicshare.readlark.ui.LinkOpener
import com.publicshare.readlark.ui.components.PlayButtonState
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** SH5, the one donation card (F10), as the Library sees it. */
interface DonationCardSource {
    /** Whether the card shows now ([DonationRule]). */
    val visible: Flow<Boolean>

    /** "Support the project": the donation page in the browser. */
    fun support()

    /** Either button: the card never comes back. */
    suspend fun dismiss()
}

/**
 * The card from what is stored (listening time, dismissed) and what is happening (the app's age,
 * whether the player is preparing). No count, no reminder and no notification: it shows once and,
 * dismissed, never again (F10, D6).
 */
class AppDonation @Inject constructor(
    private val settings: SettingsStore,
    private val links: LinkOpener,
    player: NowPlayingSource,
) : DonationCardSource {
    override val visible: Flow<Boolean> = combine(settings.settings, player.nowPlaying, sinceStart()) { s, now, age ->
        val preparing = now?.playState == PlayButtonState.Preparing
        DonationRule.shows(s.listenedSecondsTotal, s.donationCardDismissed, age, preparing)
    }.distinctUntilChanged()

    override fun support() = links.open(Links.DONATE)

    override suspend fun dismiss() = settings.update { it.copy(donationCardDismissed = true) }

    /** Milliseconds since the app's process started, once now and once the first 5 s have passed. */
    private fun sinceStart(): Flow<Long> = flow {
        val age = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
        emit(age)
        if (age < DonationRule.AFTER_START_MS) {
            delay(DonationRule.AFTER_START_MS - age)
            emit(DonationRule.AFTER_START_MS)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DonationModule {
    @Binds
    abstract fun donation(impl: AppDonation): DonationCardSource
}
