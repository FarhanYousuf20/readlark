// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.voices

import android.os.SystemClock
import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.publicshare.readlark.models.DownloadError
import com.publicshare.readlark.models.ModelSource
import com.publicshare.readlark.navigation.Route
import com.publicshare.readlark.navigation.VoiceDownloadModel
import com.publicshare.readlark.tts.api.Tiers
import com.publicshare.readlark.voice.BenchmarkHold
import com.publicshare.readlark.voice.BenchmarkState
import com.publicshare.readlark.voice.Voice
import com.publicshare.readlark.voice.VoiceBenchmarks
import com.publicshare.readlark.voice.VoiceCatalog
import com.publicshare.readlark.voice.VoiceChoice
import com.publicshare.readlark.voice.VoiceReadyNotice
import com.publicshare.readlark.voice.sizeMb
import com.publicshare.readlark.voice.tierOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import kotlin.math.ceil
import com.publicshare.readlark.models.DownloadState as Download

/**
 * VO2 and VO3 for one voice (F05): its download from the real [ModelSource], then the benchmark
 * ([VoiceBenchmarks]), then its result and the choice. Opening it starts the download when the voice
 * is not installed (VO1 Download); a running job is only shown.
 */
@HiltViewModel
class VoiceDownloadViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val downloads: ModelSource,
    private val benchmarks: VoiceBenchmarks,
    private val catalog: VoiceCatalog,
    private val choice: VoiceChoice,
    private val notice: VoiceReadyNotice,
) : ViewModel(), VoiceDownloadModel {
    private val voice = Voice.ofId(handle.toRoute<Route.VoiceDownload>().voice) ?: Voice.KOKORO
    private val entry = catalog.entry(voice)
    private val mobile = MutableStateFlow(false)
    private val pace = Pace()
    private val _confirm = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val confirm: Flow<Unit> = _confirm
    private val result = MutableStateFlow<VoiceTier?>(null)

    override val state: StateFlow<VoiceDownloadUiState> = combine(
        downloads.state,
        downloads.model,
        benchmarks.state,
        mobile,
        result,
    ) { d, model, bench, allowMobile, stored ->
        if (d is Download.NeedsConfirmation && model == voice.model) _confirm.tryEmit(Unit)
        val mine = if (model == voice.model) d else Download.Idle
        val installed = catalog.installed(voice)
        val shown = downloadUi(mine, bench, voice, installed, allowMobile, pace.minutesLeft(mine), stored)
        VoiceDownloadUiState(shown, entry?.sizeMb() ?: 0, allowMobile, voice.kind)
    }.flowOn(Dispatchers.IO) // installed() reads files on every progress tick: off Main (audit UI-17)
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoiceDownloadUiState(downloadUi(Download.Idle), 0))

    /** The voice in use before this one was installed or tested: what Keep current keeps. */
    private var before: Voice? = null

    init {
        notice.vo2Open(voice, true)
        viewModelScope.launch {
            // The selected voice and the rates come from the TTS, the package manager and files: off Main.
            val (selected, allowed, installed) = withContext(Dispatchers.IO) {
                Triple(catalog.selected(), catalog.mobileDataAllowed(), catalog.installed(voice))
            }
            before = selected
            mobile.value = allowed
            if (!installed) start() else result.value = tierOf(withContext(Dispatchers.IO) { catalog.rate(voice) })
        }
    }

    override fun onCleared() = notice.vo2Open(voice, false)

    // The downloader's start and cancel write its job file (with fsync), read free space and call
    // the system's downloader: off the main thread, one at a time in order (crash and ANR audit).
    private val downloadsIo = Dispatchers.IO.limitedParallelism(1)

    private fun start() {
        val allowed = mobile.value
        entry?.let { e -> viewModelScope.launch(downloadsIo) { downloads.start(e, allowed) } }
    }

    private fun cancelDownload() {
        viewModelScope.launch(downloadsIo) { downloads.cancel() }
    }

    /** E-DL-01 "checked again when the user returns": it starts by itself if there is room now. */
    override fun onReturn() {
        val d = downloads.state.value
        if (downloads.model.value == voice.model && d is Download.Failed && d.error is DownloadError.NoSpace) start()
    }

    override fun onCancel() = cancelDownload()

    /** E-DL-02: mobile data for this download only; the waiting job starts again allowed to use it. */
    override fun onMobileData(allowed: Boolean) {
        mobile.value = allowed
        if (downloads.model.value == voice.model && downloads.state.value !is Download.Failed) {
            cancelDownload()
            start()
        }
    }

    override fun onRetry() = start()

    override fun onConfirm(activity: Activity) = downloads.confirm(activity)

    /** VO3 Make default: this voice from now on, from the next sentence if a book is loaded. */
    override fun onMakeDefault() {
        viewModelScope.launch { choice.choose(voice) }
    }

    /** VO3 Keep current: the voice reading now becomes the listener's choice (F05: it wins afterwards). */
    override fun onKeepCurrent() {
        val live = state.value.state.let { it is DownloadState.Ready && it.tier !is VoiceTier.AheadOnly }
        val kept = before
        if (live && kept != null) viewModelScope.launch { choice.keep(kept) }
    }

    /** The pace of the download, for "about 2 min left". */
    private class Pace {
        private var first: Pair<Long, Long>? = null

        fun minutesLeft(d: Download): Int? {
            if (d !is Download.Downloading) first = null
            val now = SystemClock.elapsedRealtime() // a clock change must not bend the estimate
            val sample = (d as? Download.Downloading)?.takeIf { it.done > 0 }
            val (t0, b0) = first ?: sample?.let { (now to it.done).also { s -> first = s } } ?: (now to 0L)
            val bytesPerMs = sample?.let { (it.done - b0).toDouble() / (now - t0) } ?: 0.0
            return if (sample == null || now - t0 < MIN_SAMPLE_MS || bytesPerMs <= 0) {
                null
            } else {
                ceil((sample.total - sample.done) / bytesPerMs / MS_PER_MINUTE).toInt()
            }
        }
    }

    private companion object {
        const val MIN_SAMPLE_MS = 3_000L
        const val MS_PER_MINUTE = 60_000.0
    }
}

/**
 * What VO2/VO3 show for [voice], pure for tests: the benchmark once the voice is installed (heat and a
 * playing natural voice hold it, owner 7 Dec 2026), else the download in MB. Partial files are never
 * offered (F05).
 */
@Suppress("CyclomaticComplexMethod", "LongParameterList") // one branch per F05 state
internal fun downloadUi(
    d: Download,
    bench: BenchmarkState = BenchmarkState.Idle,
    voice: Voice = Voice.KOKORO,
    installed: Boolean = false,
    allowMobile: Boolean = false,
    minutesLeft: Int? = null,
    stored: VoiceTier? = null,
): DownloadState {
    val mb = { bytes: Long -> (bytes / BYTES_PER_MB).toInt() }
    val test = testUi(bench, voice)
    return when {
        test is DownloadState.NotCompatible -> test // its file is already gone
        test != null && (installed || d is Download.Installed) -> test
        d is Download.Waiting && d.network && !allowMobile -> DownloadState.WaitingForWifi
        d is Download.Waiting && d.network -> DownloadState.Paused(mb(d.done))
        d is Download.Waiting -> DownloadState.Downloading(mb(d.done), null, onWifi = !allowMobile)
        d is Download.Downloading -> DownloadState.Downloading(mb(d.done), minutesLeft, !allowMobile, d.retrying)
        d is Download.NeedsConfirmation -> DownloadState.Downloading(mb(d.done), null, onWifi = !allowMobile)
        d is Download.Verifying -> DownloadState.Verifying
        d is Download.Installed -> DownloadState.Testing(0f, SECONDS)
        d is Download.Failed && d.error is DownloadError.NoSpace ->
            DownloadState.NotEnoughSpace((d.error as DownloadError.NoSpace).neededMb.toInt())
        d is Download.Failed -> DownloadState.Failed
        installed -> DownloadState.Ready(stored ?: VoiceTier.LiveUpTo(1f))
        else -> DownloadState.Downloading(0, null, onWifi = !allowMobile)
    }
}

/** VO3 from the benchmark, when it is about [voice]. Not measured counts as Live up to 1.0x (F04). */
private fun testUi(bench: BenchmarkState, voice: Voice): DownloadState? = when (bench) {
    is BenchmarkState.Waiting if bench.voice == voice.id -> when (bench.why) {
        BenchmarkHold.HOT -> DownloadState.CoolingDown
        BenchmarkHold.PLAYING -> DownloadState.WaitingToTest
        BenchmarkHold.AWAY -> DownloadState.Testing(0f, SECONDS)
    }
    is BenchmarkState.Starting if bench.voice == voice.id -> DownloadState.StartingVoice
    is BenchmarkState.NotCompatible if bench.voice == voice.id -> DownloadState.NotCompatible
    is BenchmarkState.Running if bench.voice == voice.id -> DownloadState.Testing(bench.fraction, bench.secondsLeft)
    is BenchmarkState.Done if bench.voice == voice.id -> DownloadState.Ready(
        when {
            !bench.measured -> VoiceTier.LiveUpTo(1f)
            !bench.liveAt1x -> VoiceTier.AheadOnly
            else -> limitTier(bench)
        },
    )
    else -> null
}

private fun limitTier(bench: BenchmarkState.Done): VoiceTier {
    val limit = bench.liveLimitTenths ?: return VoiceTier.AheadOnly
    return if (limit >= Tiers.MAX_TENTHS) VoiceTier.AnySpeed else VoiceTier.LiveUpTo(limit / TENTHS)
}

private const val BYTES_PER_MB = 1_000_000L
private const val SECONDS = 15
private const val TENTHS = 10f
