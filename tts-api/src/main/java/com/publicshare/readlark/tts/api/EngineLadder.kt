// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException

/**
 * Crash fingerprinting (ARCHITECTURE §11.4). Before each native call a marker names the engine;
 * after it returns the marker goes. A marker still there at the next process start means that call
 * killed the process. Crashes in a row are counted per engine; at [STEP_DOWN_AFTER] the engine is
 * stepped down (F05: E-TTS-02) until its [version] changes (an app or model update) or [reset]
 * (Try again). Lives in `noBackupFilesDir/engines/` (A3): never backed up, rebuilt by use.
 *
 * Files hold only engine ids, versions and counts: never text (A6).
 */
class CrashLedger(private val dir: File) {
    private val lock = Any()

    /** At process start: every marker left behind is one crash of its engine (a native crash). */
    fun collect(): List<EngineId> = synchronized(lock) {
        val left = File(dir, MARKERS).listFiles().orEmpty().filter { it.isFile }
        left.mapNotNull { marker ->
            val record = read(marker)
            marker.delete()
            record?.let { (engine, version) -> engine.also { record(it, version, crashed = true) } }
        }
    }

    /** Before a native call. */
    fun before(engine: EngineId, version: String) = synchronized(lock) {
        write(file(MARKERS, engine), "${engine.value}\n$version")
    }

    /**
     * After the call returned: [crashed] if it failed as a crash; true when that stepped [engine] down.
     * With [count] false only the marker goes and the count stays as it was: an engine's start is no
     * success to count, so two crashes in a row while speaking, with the app restarted in between,
     * still step the engine down (§11.4; crash and ANR audit, 9 Dec 2026).
     */
    fun after(engine: EngineId, version: String, crashed: Boolean, count: Boolean = true): Boolean =
        synchronized(lock) {
            file(MARKERS, engine).delete()
            count && record(engine, version, crashed)
        }

    /** Whether [engine] at [version] is stepped down. */
    fun steppedDown(engine: EngineId, version: String): Boolean =
        synchronized(lock) { crashes(engine, version) >= STEP_DOWN_AFTER }

    /** Try again (VO1): the engine is back on the ladder with a clean count. */
    fun reset(engine: EngineId) = synchronized(lock) { file(CRASHES, engine).delete(); Unit }

    /** Counts a crash, or clears the count after a success (only crashes *in a row* count). */
    private fun record(engine: EngineId, version: String, crashed: Boolean): Boolean {
        val before = crashes(engine, version)
        if (!crashed) {
            if (before in 1 until STEP_DOWN_AFTER) file(CRASHES, engine).delete() // a write only when there is a count
            return false
        }
        write(file(CRASHES, engine), "$version\n${before + 1}")
        return before + 1 == STEP_DOWN_AFTER
    }

    private fun crashes(engine: EngineId, version: String): Int {
        val (stored, n) = read(file(CRASHES, engine)) ?: return 0
        return if (stored.value == version) n.toIntOrNull() ?: 0 else 0 // a new version starts clean
    }

    @Suppress("SwallowedException") // an unreadable record counts as absent
    private fun read(file: File): Pair<EngineId, String>? = try {
        file.takeIf { it.isFile }?.readLines()?.takeIf { it.size >= 2 }?.let { EngineId(it[0]) to it[1] }
    } catch (e: IOException) {
        null
    }

    private fun write(file: File, body: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(body)
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private fun file(folder: String, engine: EngineId): File {
        val name = engine.value.map { if (it.isLetterOrDigit() || it == '-') it else '_' }.joinToString("")
        return File(File(dir, folder), name)
    }

    companion object {
        /** §11.4, F05: two crashes in a row step the ladder down one rung. */
        const val STEP_DOWN_AFTER = 2

        private const val MARKERS = "markers"
        private const val CRASHES = "crashes"
    }
}

/**
 * Wraps an engine with §11.4's markers. A crash (an exception from the engine, or
 * [SynthFailure.CRASHED]) counts; [retired] turns true when the count steps the engine down, and
 * the playback engine then moves on to the next rung at the next sentence boundary (§11.5).
 */
class GuardedSynthesizer(
    private val inner: Synthesizer,
    private val ledger: CrashLedger,
    /** The app and model version this count belongs to (`<appVersion>/<modelSha>`). */
    private val version: String,
    /** False for the last rung: there is nothing to step down to, so it keeps going. */
    private val canRetire: Boolean = true,
) : Synthesizer by inner {
    @Volatile var retired: Boolean = false
        private set

    // The message may hold book text (A6), and to the ladder any exception is a crash.
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    override suspend fun synthesize(text: String, renderBand: Float, out: File): SynthResult {
        ledger.before(engineId, version)
        val result = try {
            inner.synthesize(text, renderBand, out)
        } catch (e: CancellationException) {
            // Not a call that went well: a seek between two crashes must not clear their count (PB-14).
            ledger.after(engineId, version, crashed = false, count = false)
            throw e
        } catch (e: RuntimeException) {
            SynthResult.Failed(SynthFailure.CRASHED)
        }
        val crashed = result is SynthResult.Failed && result.reason == SynthFailure.CRASHED
        if (ledger.after(engineId, version, crashed) && canRetire) retired = true
        return result
    }
}
