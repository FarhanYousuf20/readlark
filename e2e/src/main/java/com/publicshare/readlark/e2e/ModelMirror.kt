// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * A model mirror on the phone itself (127.0.0.1), for the download tests (F05-AT03 to AT05, A5
 * AT-03): it serves [files] by path as a release host would, with byte ranges and an ETag so the
 * system's downloader can resume, at most [bytesPerSecond]. It counts requests and bytes sent.
 * Debug builds of Readlark allow plain HTTP to this address only (network security config).
 */
class ModelMirror(
    private val files: Map<String, ByteArray>,
    @Volatile var bytesPerSecond: Long = Long.MAX_VALUE,
    /** Files too large to hold in memory (a real voice model): their size, and their bytes from an offset on. */
    private val large: Map<String, Large> = emptyMap(),
) : Closeable {
    /** A file served from a stream, as `scripts/push-models.sh --stage` left it on the device. */
    class Large(val size: Long, val open: (from: Long) -> InputStream)

    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName(HOST))

    /** Every GET, by path, in order. */
    val requests: MutableList<String> = CopyOnWriteArrayList()

    /** Body bytes sent so far. */
    val sent = AtomicLong()

    init {
        thread(isDaemon = true, name = "model-mirror") {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { socket.use(::serveQuietly) }
            }
        }
    }

    fun url(path: String) = "http://$HOST:${server.localPort}/$path"

    override fun close() = server.close()

    /** A client that hangs up mid-body (the downloader pausing, a test ending) is no error. */
    private fun serveQuietly(socket: Socket) {
        try {
            serve(socket)
        } catch (ignored: java.io.IOException) {
            // the next request starts afresh
        }
    }

    private fun serve(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.US_ASCII))
        val request = reader.readLine().orEmpty().split(' ')
        val method = request.getOrElse(0) { "" }
        val path = request.getOrElse(1) { "" }
        val headers = generateSequence { reader.readLine()?.takeIf { it.isNotEmpty() } }
            .map { it.split(':', limit = 2) }
            .filter { it.size == 2 }
            .associate { it[0].trim().lowercase() to it[1].trim() }
            .toMap()
        val out = socket.getOutputStream()
        val big = large[path.removePrefix("/")]
        if (big != null) return serveLarge(out, method, path, big, headers["range"])
        val body = files[path.removePrefix("/")]
        if (body == null) {
            out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            return
        }
        if (method == "GET") requests += path.removePrefix("/")
        val from = headers["range"]?.removePrefix("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0
        val status = if (from > 0) "206 Partial Content" else "200 OK"
        val head = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: application/octet-stream\r\n")
            append("Content-Length: ${body.size - from}\r\n")
            if (from > 0) append("Content-Range: bytes $from-${body.size - 1}/${body.size}\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("ETag: \"${body.size}-${body.contentHashCode()}\"\r\n") // resume needs one
            append("Connection: close\r\n\r\n")
        }
        out.write(head.toByteArray(Charsets.US_ASCII))
        if (method == "GET") send(out, body, from.toInt())
        out.flush()
    }

    private fun serveLarge(out: OutputStream, method: String, path: String, file: Large, range: String?) {
        if (method == "GET") requests += path.removePrefix("/")
        val from = range?.removePrefix("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0
        val head = buildString {
            append("HTTP/1.1 ${if (from > 0) "206 Partial Content" else "200 OK"}\r\n")
            append("Content-Type: application/octet-stream\r\n")
            append("Content-Length: ${file.size - from}\r\n")
            if (from > 0) append("Content-Range: bytes $from-${file.size - 1}/${file.size}\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("ETag: \"large-${file.size}\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(head.toByteArray(Charsets.US_ASCII))
        if (method != "GET") return out.flush()
        val pace = Pace()
        file.open(from).use { input ->
            val buffer = ByteArray(CHUNK)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                sent.addAndGet(n.toLong())
                pace.after(n)
            }
        }
        out.flush()
    }

    private fun send(out: OutputStream, body: ByteArray, from: Int) {
        var at = from
        val pace = Pace()
        while (at < body.size) {
            val n = minOf(CHUNK, body.size - at)
            out.write(body, at, n)
            at += n
            sent.addAndGet(n.toLong())
            pace.after(n)
        }
    }

    /**
     * Holds one response to [bytesPerSecond] by the time since it started (or since the rate last
     * changed), not per chunk: a per-chunk sleep in whole milliseconds rounds to 0 above 16 MB/s,
     * which left the fast rate unthrottled (a 295 MB file in 1.6 s on API 28).
     */
    private inner class Pace {
        private var rate = bytesPerSecond
        private var start = System.nanoTime()
        private var bytes = 0L

        fun after(n: Int) {
            val now = bytesPerSecond
            if (now != rate) {
                rate = now
                start = System.nanoTime()
                bytes = 0
            }
            bytes += n
            if (rate == Long.MAX_VALUE) return
            val wait = start + bytes * NANOS / rate - System.nanoTime()
            if (wait > 0) Thread.sleep(wait / NANOS_PER_MILLI, (wait % NANOS_PER_MILLI).toInt())
        }
    }

    private companion object {
        const val HOST = "127.0.0.1"
        const val BACKLOG = 16
        const val CHUNK = 16 * 1024
        const val NANOS = 1_000_000_000L
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
