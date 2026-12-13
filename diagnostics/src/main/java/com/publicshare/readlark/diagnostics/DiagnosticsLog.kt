// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.diagnostics

import java.io.File
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** One logged event: when ([at], epoch ms), what ([event]) and its values, all safe to share. */
data class LogEntry(val at: Long, val event: String, val props: Map<String, String>)

/**
 * The private ring log (F10, ARCHITECTURE §16): append-only, at most [maxBytes] (5 MB) and
 * [maxAgeMs] (7 days), oldest dropped first. It lives in its own folder in `noBackupFilesDir`, is
 * never backed up and leaves the phone only when the listener shares it.
 *
 * It never records book data (NFR-PRV-01): a value is a number, a boolean, an enum, or a short
 * lowercase token ([Safe]); any other string, which is where a title or a file name would hide, is
 * written as "redacted". Documents appear only as [docTag]. Writing never blocks the caller: lines go
 * to one background thread; a full or broken disk drops the line, never the app.
 */
class DiagnosticsLog(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val maxBytes: Long = MAX_BYTES,
    private val maxAgeMs: Long = MAX_AGE_MS,
    private val writer: Executor = Executors.newSingleThreadExecutor { job ->
        Thread(job, "diagnostics").apply { isDaemon = true }
    },
) {
    private val lock = Any()

    /** Logs [event] with [props]; see [Safe] for what a value may be. */
    fun log(event: String, vararg props: Pair<String, Any?>) {
        val line = format(now(), Safe.token(event), props.associate { (k, v) -> Safe.token(k) to Safe.value(v) })
        writer.execute { append(line) }
    }

    /** The last 7 days, newest first. */
    fun entries(): List<LogEntry> = synchronized(lock) {
        val since = now() - maxAgeMs
        // A file that cannot be read is skipped, not a crash of the diagnostics screen (audit DS-22).
        files().flatMap { f -> runCatching { f.readLines() }.getOrDefault(emptyList()).mapNotNull(::parse) }
            .filter { it.at >= since }
            .sortedByDescending { it.at }
    }

    /** Bytes on disk. */
    fun sizeBytes(): Long = synchronized(lock) { files().sumOf { it.length() } }

    /** Deletes the whole log at once (ST3 Clear). */
    fun clear() = synchronized(lock) { files().forEach { it.delete() } }

    /** The text to share: [header] lines, then every entry, oldest first. */
    fun export(header: List<String>): String = buildString {
        header.forEach { appendLine(it) }
        appendLine()
        entries().asReversed().forEach { appendLine(format(it.at, it.event, it.props)) }
    }

    /** Waits until every line logged so far is on disk (tests and Share). */
    fun flush() {
        val done = java.util.concurrent.CountDownLatch(1)
        writer.execute { done.countDown() }
        done.await()
    }

    @Suppress("SwallowedException") // a full or broken disk drops the line; nothing about it is worth more
    private fun append(line: String) = synchronized(lock) {
        try {
            dir.mkdirs()
            val current = files().lastOrNull()?.takeIf { it.length() + line.length < FILE_BYTES }
                ?: File(dir, "$PREFIX${now()}$SUFFIX")
            current.appendText(line + "\n")
            trim()
        } catch (e: java.io.IOException) {
            Unit // a full or broken disk drops this line; logging never stops the app
        }
    }

    /** Oldest files first go: past the size cap, or wholly older than 7 days. */
    private fun trim() {
        val all = files().toMutableList()
        val since = now() - maxAgeMs
        while (all.size > 1 && (all.sumOf { it.length() } > maxBytes || all.first().lastModified() < since)) {
            all.removeAt(0).delete()
        }
    }

    /** Oldest first: names carry the time they were started. */
    private fun files(): List<File> = dir.listFiles { f -> f.name.startsWith(PREFIX) && f.name.endsWith(SUFFIX) }
        ?.sortedBy { it.name.removePrefix(PREFIX).removeSuffix(SUFFIX).toLongOrNull() ?: 0L }
        .orEmpty()

    companion object {
        const val MAX_BYTES = 5L * 1024 * 1024
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

        /** Each file's size before a new one starts, so the oldest can be dropped whole. */
        const val FILE_BYTES = 256L * 1024
        private const val PREFIX = "log-"
        private const val SUFFIX = ".txt"

        /** A document as the log shows it: the first 8 characters of its SHA-256 (F10). */
        fun docTag(docSha: String): String = docSha.take(DOC_TAG).lowercase(Locale.ROOT)

        private const val DOC_TAG = 8

        internal fun format(at: Long, event: String, props: Map<String, String>): String =
            (listOf(at.toString(), event) + props.map { (k, v) -> "$k=$v" }).joinToString("\t")

        internal fun parse(line: String): LogEntry? {
            val parts = line.split('\t')
            val at = parts.getOrNull(0)?.toLongOrNull()
            val event = parts.getOrNull(1)
            if (at == null || event == null) return null
            val props = parts.drop(2).mapNotNull { p ->
                p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] }
            }
            return LogEntry(at, event, props.toMap())
        }
    }
}

/** What a logged value may be (F10 "never records"). */
object Safe {
    /** Lowercase letters, digits and `_ . : -`, at most 40: event names, codes, voice ids, hashes. */
    private val TOKEN = Regex("^[a-z0-9][a-z0-9_.:-]{0,39}$")
    const val REDACTED = "redacted"

    fun value(v: Any?): String = when (v) {
        null -> "-"
        is Boolean -> v.toString()
        is Int, is Long, is Short, is Byte -> v.toString()
        is Float -> String.format(Locale.ROOT, "%.2f", v)
        is Double -> String.format(Locale.ROOT, "%.2f", v)
        is Enum<*> -> v.name.lowercase(Locale.ROOT)
        is String -> token(v)
        else -> REDACTED
    }

    /** [s] if it is a token, else "redacted": a title, a file name or any typed text never passes. */
    fun token(s: String): String = if (TOKEN.matches(s)) s else REDACTED
}
