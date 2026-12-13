// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** One transfer as the system's downloader reports it. */
data class TransferStatus(val phase: Phase, val bytes: Long) {
    enum class Phase {
        PENDING,
        RUNNING,

        /** Paused by the system until a network it may use is back (E-DL-02). */
        WAITING_FOR_NETWORK,

        /** Paused by the system before its own retry. */
        WAITING_TO_RETRY,
        SUCCESSFUL,
        FAILED,

        /** Failed because the disk filled (F05 "Storage fills during download": E-DL-01). */
        FAILED_NO_SPACE,

        /** Paused until the listener agrees in a system dialog ([ModelSource.confirm]), as Play asks. */
        NEEDS_CONFIRMATION,
    }
}

/**
 * What [ModelDownloader] needs from a downloader that outlives the process: `DownloadManager` in
 * the app, a fake in tests. Requests carry nothing but the URL (A4 §2).
 */
interface Transfer {
    /** Starts fetching [url] into a file named [fileName]; [allowMobileData] off means Wi-Fi only. */
    fun enqueue(url: String, fileName: String, allowMobileData: Boolean): Long

    /** Null when the system no longer knows [id]. */
    fun query(id: Long): TransferStatus?

    /** The finished file of [id]. */
    fun fileOf(id: Long): File?

    /** Stops [id] and deletes whatever it wrote. */
    fun remove(id: Long)

    /**
     * Shows the system's own dialog for [id], which waits in [phase] (WAITING_FOR_NETWORK or
     * NEEDS_CONFIRMATION), over [activity]; false if this downloader has none. Called on the main
     * thread: no blocking call.
     */
    fun confirm(id: Long, phase: TransferStatus.Phase, activity: android.app.Activity): Boolean = false
}

/**
 * Where a model comes from, in the order to try (ARCHITECTURE §14): `foss`, the manifest's mirror
 * URLs; `play`, its asset pack. A model with none cannot be fetched by that flavor.
 */
fun interface ModelSources {
    fun of(entry: ModelEntry): List<String>
}

/** What the download screens show (F05 States). */
sealed interface DownloadState {
    data object Idle : DownloadState

    /** E-DL-02 while [network]; otherwise the backoff before the next try. */
    data class Waiting(val network: Boolean, val done: Long, val total: Long) : DownloadState

    /** "{done} of {total} MB"; [retrying] after a damaged file: "The download was damaged. Trying again." */
    data class Downloading(val done: Long, val total: Long, val retrying: Boolean) : DownloadState

    /** Waiting for the listener to agree in the system's dialog; the screen offers [ModelSource.confirm]. */
    data class NeedsConfirmation(val done: Long, val total: Long) : DownloadState

    /** "Checking the file…" */
    data object Verifying : DownloadState

    data class Installed(val modelId: String) : DownloadState

    data class Failed(val error: DownloadError) : DownloadState
}

/** The diagnostics event `model_download` (F10): the model's id, sizes, timing and mirror index; never a URL. */
fun interface DownloadLog {
    fun log(voice: String, bytes: Long, result: String, ms: Long, mirrorIndex: Int)
}

/** A4 §3's `ModelSource`: one implementation per flavor; `DownloadManager` behind [ModelDownloader] in `foss`. */
interface ModelSource {
    val state: StateFlow<DownloadState>

    /** The model [state] is about (a job's, or the last start's, failed or installed); null when idle. */
    val model: StateFlow<String?>

    /** Starts [entry]; a second call while a job exists is ignored (F05: duplicate taps). */
    fun start(entry: ModelEntry, allowMobileData: Boolean)

    /** Removes the job and every partial file (A4 §2). */
    fun cancel()

    /** Opens the system's consent dialog when the download waits for one (Play: a large download, mobile data). */
    fun confirm(activity: android.app.Activity)
}

/**
 * The download contract (ARCHITECTURE §14, A4 §2) over a [Transfer]: the space check before
 * anything starts, the mirrors in order, retries with backoff, the stall rule, then the verified
 * install ([ModelInstaller]). The job is saved ([JobStore]), so a process death loses nothing: the
 * system's downloader goes on, and [resume] at the next start picks the job up where it is
 * (F05-AT03). Nothing it logs names a file or a URL: the model id, sizes and the mirror's index.
 */
@Suppress(
    "LongParameterList", // the downloader, installer, job file, free space, clock, scope, sources, log, gate
    "TooManyFunctions", // the contract's steps, one small function each
)
class ModelDownloader(
    private val transfer: Transfer,
    private val installer: ModelInstaller,
    private val jobs: JobStore,
    private val store: ModelStore,
    private val freeBytes: () -> Long,
    private val now: () -> Long,
    private val scope: CoroutineScope,
    private val sources: ModelSources = ModelSources(ModelEntry::mirrors),
    private val log: DownloadLog = DownloadLog { _, _, _, _, _ -> },
    /**
     * Whether the process may call the system's downloader now. A cached process must not: Android
     * freezes the downloads provider with it, and the next query waits forever (seen on API 36). The
     * app passes "visible, or playing in its foreground service"; the system download goes on
     * meanwhile, and the install follows when the app is active again (F05: "on return").
     */
    private val canPoll: () -> Boolean = { true },
) : ModelSource {
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    override val state: StateFlow<DownloadState> = _state.asStateFlow()
    private val _model = MutableStateFlow<String?>(null)
    override val model: StateFlow<String?> = _model.asStateFlow()

    private var driver: Job? = null

    /** The transfer and the dialog it waits for, kept by the driver so [confirm] needs no I/O. */
    @Volatile private var waitingOn: Pair<Long, TransferStatus.Phase>? = null
    private val lock = Any()

    // A start that cannot even begin (the job file not written, free space unreadable) is E-DL-04, not
    // a crash in the screen that asked (crash and ANR audit, 9 Dec 2026).
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // the state says it failed; nothing else to do
    override fun start(entry: ModelEntry, allowMobileData: Boolean): Unit = synchronized(lock) {
        try {
            startLocked(entry, allowMobileData)
        } catch (e: Exception) {
            runCatching { jobs.clear() }
            _state.value = DownloadState.Failed(DownloadError.AllFailed)
        }
    }

    private fun startLocked(entry: ModelEntry, allowMobileData: Boolean) {
        val noSpace = DownloadPolicy.spaceCheck(freeBytes(), entry.bytes)
        if (jobs.load() == null) _model.value = entry.id
        when {
            jobs.load() != null -> Unit // a job exists: duplicate tap
            store.installed(entry) != null -> _state.value = DownloadState.Installed(entry.id)
            sources.of(entry).isEmpty() -> _state.value = DownloadState.Failed(DownloadError.AllFailed)
            noSpace != null -> {
                _state.value = DownloadState.Failed(noSpace)
                log.log(entry.id, entry.bytes, NO_SPACE, 0, 0)
            }
            else -> {
                jobs.save(DownloadJob(entry, 0, 0, transferId = null, retryAt = 0, allowMobileData, now()))
                drive()
            }
        }
    }

    /** At process start: an unfinished job goes on; nothing else happens (F05-AT08: no new download). */
    fun resume() = synchronized(lock) {
        installer.sweep()
        jobs.load()?.let { _model.value = it.entry.id }
        if (jobs.load() != null) drive()
    }

    override fun confirm(activity: android.app.Activity) {
        waitingOn?.let { (id, phase) -> transfer.confirm(id, phase, activity) }
    }

    override fun cancel() = synchronized(lock) {
        driver?.cancel()
        driver = null
        runCatching { jobs.load() }.getOrNull()?.let { runCatching { end(it, "cancelled", DownloadState.Idle) } }
        _state.value = DownloadState.Idle
        _model.value = null
    }

    private fun drive() {
        if (driver?.isActive == true) return
        driver = scope.launch {
            var wait = Wait(0, Progress(-1, now()))
            while (isActive && !wait.done) {
                val job = jobs.load()
                wait = when {
                    job == null -> wait.copy(done = true)
                    !canPoll() -> Wait(IDLE_MS, wait.progress.copy(at = now())) // time not watched is no stall
                    else -> guarded(job, wait.progress)
                }
                if (!wait.done) delay(wait.ms)
            }
        }
    }

    /** Bytes seen last and when they last grew: the stall rule's memory (in memory only). */
    private data class Progress(val bytes: Long, val at: Long)

    private data class Wait(val ms: Long, val progress: Progress, val done: Boolean = false)

    /**
     * One look at the job. A downloader that throws (Play not installed, a revoked permission) is a
     * failed try, retried like any other, never a crash of the app.
     */
    // Whatever the system downloader throws ends this try only; the outcome is logged, never the message.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun guarded(job: DownloadJob, progress: Progress): Wait = try {
        job.transferId?.let { poll(job, it, progress) } ?: begin(job, progress)
    } catch (e: Exception) { // Play's ApiException is checked; not suspend, so no cancellation passes here
        Wait(0, progress, done = failedTry(job))
    }

    /**
     * A try that threw counts as failed. If recording that throws too (the job file not written on a
     * full disk, the downloader refusing the removal), the download ends as E-DL-04 instead of the
     * exception escaping this catch and killing the process (crash and ANR audit, 9 Dec 2026).
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun failedTry(job: DownloadJob): Boolean = try {
        after(job, Outcome.FAILED)
    } catch (e: Exception) {
        runCatching { job.transferId?.let(transfer::remove) }
        runCatching { jobs.clear() }
        _state.value = DownloadState.Failed(DownloadError.AllFailed)
        true
    }

    /** Before a try: the backoff, then the request to the job's mirror. */
    private fun begin(job: DownloadJob, progress: Progress): Wait {
        val left = job.retryAt - now()
        if (left > 0) {
            _state.value = DownloadState.Waiting(network = false, done = 0, total = job.entry.bytes)
            return Wait(minOf(left, POLL_MS), progress)
        }
        val started = transfer.enqueue(sources.of(job.entry)[job.mirror], job.entry.fileName, job.allowMobileData)
        val kept = synchronized(lock) { current(job).also { if (it) jobs.save(job.copy(transferId = started)) } }
        // Cancelled while it was asked for: that transfer is not wanted (audit DS-07).
        if (!kept) runCatching { transfer.remove(started) }
        return Wait(0, Progress(-1, now()), done = !kept)
    }

    private fun poll(job: DownloadJob, id: Long, progress: Progress): Wait {
        val status = transfer.query(id) ?: TransferStatus(TransferStatus.Phase.FAILED, 0)
        val dialog = status.phase == TransferStatus.Phase.WAITING_FOR_NETWORK ||
            status.phase == TransferStatus.Phase.NEEDS_CONFIRMATION
        waitingOn = if (dialog) id to status.phase else null
        return when (status.phase) {
            TransferStatus.Phase.SUCCESSFUL -> finish(job, id)
            TransferStatus.Phase.FAILED -> Wait(0, progress, done = after(job, Outcome.FAILED))
            TransferStatus.Phase.FAILED_NO_SPACE -> Wait(0, progress, done = end(job, NO_SPACE, noSpace(job)))
            TransferStatus.Phase.WAITING_FOR_NETWORK -> {
                _state.value = DownloadState.Waiting(network = true, done = status.bytes, total = job.entry.bytes)
                Wait(POLL_MS, Progress(status.bytes, now())) // no stall while the system waits for a network
            }
            TransferStatus.Phase.NEEDS_CONFIRMATION -> {
                _state.value = DownloadState.NeedsConfirmation(done = status.bytes, total = job.entry.bytes)
                Wait(POLL_MS, Progress(status.bytes, now())) // nor while it waits for the listener
            }
            else -> running(job, status, progress)
        }
    }

    private fun running(job: DownloadJob, status: TransferStatus, progress: Progress): Wait {
        val seen = if (status.bytes > progress.bytes) Progress(status.bytes, now()) else progress
        if (now() - seen.at >= DownloadPolicy.STALL_MS) return Wait(0, seen, done = after(job, Outcome.STALLED))
        _state.value = DownloadState.Downloading(status.bytes, job.entry.bytes, retrying = job.lastDamaged)
        return Wait(POLL_MS, seen)
    }

    private fun finish(job: DownloadJob, id: Long): Wait {
        _state.value = DownloadState.Verifying
        val result = transfer.fileOf(id)?.let { installer.install(job.entry, it) } ?: InstallResult.Failed
        val done = when (result) {
            is InstallResult.Installed -> end(job, "installed", DownloadState.Installed(job.entry.id))
            InstallResult.Damaged -> after(job, Outcome.DAMAGED)
            // Out of space only when it is: a lost file or a refused rename is a failed download (DS-07).
            InstallResult.Failed -> if (freeBytes() < job.entry.bytes) {
                end(job, NO_SPACE, noSpace(job))
            } else {
                end(job, "failed", DownloadState.Failed(DownloadError.AllFailed))
            }
        }
        return Wait(0, Progress(-1, now()), done)
    }

    /** Applies the policy after [outcome]; true when the job is over. */
    private fun after(job: DownloadJob, outcome: Outcome): Boolean {
        val result = outcome.name.lowercase(java.util.Locale.ROOT)
        return when (val next = DownloadPolicy.next(job.mirror, job.attempt, outcome, sources.of(job.entry).size)) {
            is Next.Retry -> {
                job.transferId?.let(transfer::remove) // and every partial file
                log.log(job.entry.id, job.entry.bytes, result, now() - job.startedAt, job.mirror)
                val damaged = outcome == Outcome.DAMAGED || (job.lastDamaged && next.mirror == job.mirror)
                val retry = job.copy(
                    mirror = next.mirror,
                    attempt = next.attempt,
                    transferId = null,
                    retryAt = now() + next.afterMs,
                    lastDamaged = damaged,
                )
                if (!synchronized(lock) { current(job).also { if (it) jobs.save(retry) } }) return true
                if (damaged) _state.value = DownloadState.Downloading(0, job.entry.bytes, retrying = true)
                false
            }
            is Next.GiveUp -> end(job, result, DownloadState.Failed(next.error))
        }
    }

    /**
     * Ends [job]: the system's record and its partial file go, then the job; always true. A job the
     * listener cancelled meanwhile keeps the state cancel set (audit DS-07).
     */
    private fun end(job: DownloadJob, result: String, state: DownloadState): Boolean {
        runCatching { job.transferId?.let(transfer::remove) } // the downloader may refuse; the job ends anyway
        log.log(job.entry.id, job.entry.bytes, result, now() - job.startedAt, job.mirror)
        synchronized(lock) {
            if (current(job)) {
                jobs.clear()
                _state.value = state
            }
        }
        return true
    }

    /**
     * Whether [job] is still the one on file: false once cancelled, or replaced by a new start. A job
     * file that cannot be read counts as still on, so the download can still end.
     */
    private fun current(job: DownloadJob): Boolean =
        runCatching { jobs.load() }.fold(onSuccess = { it?.startedAt == job.startedAt }, onFailure = { true })

    private fun noSpace(job: DownloadJob) =
        DownloadState.Failed(DownloadError.NoSpace(DownloadPolicy.neededMb(job.entry.bytes)))

    companion object {
        /** How often a running transfer is looked at. */
        const val POLL_MS = 500L

        /** How often a process that may not poll checks again. */
        const val IDLE_MS = 2_000L

        private const val NO_SPACE = "no_space"
    }
}
