// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.voice

import com.publicshare.readlark.R
import com.publicshare.readlark.models.DownloadState
import com.publicshare.readlark.models.ModelSource
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.nowplaying.PlayerConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * F11 step 8: a natural voice that finishes installing while a book is loaded in another voice
 * offers itself: "Natural voice is ready. It takes over at the next sentence." with Switch. Ignored,
 * the book stays in its voice. VO2 makes its own offer (VO3), so not while it is open for that voice.
 *
 * Only once the benchmark after the install says the voice is Live at 1.0x on this phone (owner,
 * 8 Dec 2026): a voice that cannot keep up is not offered, as F05 does not make it the default. It
 * is still in Voices with its Prepare-ahead tag, where the listener can choose it.
 */
@Singleton
class VoiceReadyNotice @Inject constructor(
    private val downloads: ModelSource,
    private val benchmarks: VoiceBenchmarks,
    private val player: PlayerConnection,
    private val events: AppEvents,
    private val choice: VoiceChoice,
) {
    private val onVo2 = ConcurrentHashMap.newKeySet<Voice>()
    private val offers = ReadyOffers()

    fun vo2Open(voice: Voice, open: Boolean) {
        if (open) onVo2 += voice else onVo2 -= voice
    }

    fun watch(scope: CoroutineScope) {
        scope.launch {
            downloads.state.filterIsInstance<DownloadState.Installed>().collect { installed ->
                Voice.ofModel(installed.modelId)?.let(offers::installed)
            }
        }
        scope.launch {
            benchmarks.results.collect { done ->
                val voice = offers.result(done) ?: return@collect
                val reading = player.state.value ?: return@collect
                if (voice in onVo2 || Voice.ofEngine(reading.voice) == voice) return@collect
                events.send(AppEvent.Snackbar(R.string.voice_ready_snackbar, R.string.action_switch) {
                    scope.launch { choice.choose(voice) }
                })
            }
        }
    }
}

/**
 * Which just-installed voices wait for their first benchmark result, and whether that result makes
 * an offer: once per install, and only when it counts as Live at 1.0x. A result for a voice that did
 * not just install (VO1's Test again, an app update) offers nothing.
 */
class ReadyOffers {
    private val waiting = ConcurrentHashMap.newKeySet<Voice>()

    fun installed(voice: Voice) {
        waiting += voice
    }

    /** The voice to offer for [done], or null. */
    fun result(done: BenchmarkState.Done): Voice? {
        val voice = waiting.firstOrNull { it.id == done.voice } ?: return null
        waiting -= voice
        return voice.takeIf { done.countsAsLive }
    }
}
