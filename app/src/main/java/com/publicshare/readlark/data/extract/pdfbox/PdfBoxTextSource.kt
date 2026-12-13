// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract.pdfbox

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import com.publicshare.readlark.text.PageText
import com.publicshare.readlark.text.PdfOpenError
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextDocument
import com.publicshare.readlark.text.PdfTextSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.net.URI
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * [PdfTextSource] over [PdfBoxTextService] in the isolated `:pdf` process (P4-03b). If the
 * process dies mid-page (a crash or its watchdog), that page fails and the next one reconnects.
 */
class PdfBoxTextSource @Inject constructor(@ApplicationContext private val context: Context) : PdfTextSource {
    /** On any failure the binding goes, or the `:pdf` process would stay bound for good (audit DS-02). */
    // The isolated process died or refused: a damaged file; no detail is kept (it may name the file).
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override suspend fun open(uri: URI): PdfOpenResult {
        val connection = Connection.bind(context)
        return try {
            opened(connection, Uri.parse(uri.toString()))
        } catch (e: CancellationException) {
            connection.unbind()
            throw e
        } catch (e: Exception) {
            connection.unbind()
            PdfOpenResult.Failed(PdfOpenError.DAMAGED)
        }
    }

    private suspend fun opened(connection: Connection, uri: Uri): PdfOpenResult {
        val handle = connection.open(uri)
        if (handle > 0) return PdfOpenResult.Opened(Document(uri, connection, handle))
        connection.unbind()
        return PdfOpenResult.Failed(
            when (handle) {
                PdfBoxTextService.NEEDS_PASSWORD -> PdfOpenError.LOCKED
                ACCESS_LOST -> PdfOpenError.ACCESS_LOST
                else -> PdfOpenError.DAMAGED
            },
        )
    }

    /** The PDF's metadata Title (F01), read in the isolated process; null if none or unreadable. */
    /**
     * The PDF's metadata title, or null. Any failure is null (crash and ANR audit, 9 Dec 2026): the
     * isolated `:pdf` process can die on a huge or odd PDF (DeadObjectException), or fail to bind, and
     * the importer then names the book from its file instead of the app crashing.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // a title is optional; the import goes on
    suspend fun title(uri: URI): String? = try {
        titleOrNull(uri)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun titleOrNull(uri: URI): String? {
        val connection = Connection.bind(context)
        var handle = 0
        return try {
            handle = connection.open(Uri.parse(uri.toString()))
            if (handle <= 0) null else withContext(Dispatchers.IO) { connection.service.title(handle) }
        } finally {
            // Closed even when the import's 1.5 s wait gave up meanwhile: the document holds up to
            // 256 MB in the `:pdf` process (audit DS-12).
            withContext(NonCancellable) {
                if (handle > 0) runCatching { connection.service.close(handle) }
                connection.unbind()
            }
        }
    }

    private inner class Document(private val uri: Uri, private var connection: Connection?, private var handle: Int) :
        PdfTextDocument {
        override val pageCount: Int = checkNotNull(connection).service.pageCount(handle)

        @Suppress("TooGenericExceptionCaught", "SwallowedException") // I11: a dead process fails one page.
        override suspend fun page(index: Int): PageText = try {
            val live = connection ?: reconnect()
            withContext(Dispatchers.IO) { PdfBoxPage.unpack(index, live.service.page(handle, index)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            connection?.unbind()
            connection = null
            PdfBoxPage.failed(index)
        }

        @Suppress("TooGenericExceptionCaught") // unbound on any failure, then rethrown
        private suspend fun reconnect(): Connection {
            val fresh = Connection.bind(context)
            try {
                handle = fresh.open(uri)
                check(handle > 0) { "reopen failed" }
            } catch (e: Throwable) {
                fresh.unbind() // not left bound when the reopen fails (DS-02)
                throw e
            }
            connection = fresh
            return fresh
        }

        override fun close() {
            connection?.let { runCatching { it.service.close(handle) }; it.unbind() }
            connection = null
        }
    }

    /** One binding to the service. */
    private class Connection(
        private val context: Context,
        private val binding: ServiceConnection,
        val service: IPdfTextService,
    ) {
        /** Opens [uri] in the service: a handle, or a negative error. */
        @Suppress("SwallowedException") // A file that cannot be opened is E-IMP-05, reported as a code.
        suspend fun open(uri: Uri): Int = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { service.open(it) } ?: ACCESS_LOST
            } catch (e: FileNotFoundException) {
                ACCESS_LOST
            } catch (e: SecurityException) {
                ACCESS_LOST
            }
        }

        fun unbind() {
            runCatching { context.unbindService(binding) }
        }

        companion object {
            suspend fun bind(context: Context): Connection = suspendCancellableCoroutine { cont ->
                val binding = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                        val service = IPdfTextService.Stub.asInterface(binder)
                        if (cont.isActive) cont.resume(Connection(context, this, service))
                    }

                    override fun onServiceDisconnected(name: ComponentName) = Unit
                }
                val intent = Intent(context, PdfBoxTextService::class.java)
                check(context.bindService(intent, binding, Context.BIND_AUTO_CREATE)) { "cannot bind :pdf" }
                cont.invokeOnCancellation { runCatching { context.unbindService(binding) } }
            }
        }
    }

    private companion object {
        const val ACCESS_LOST = -3
    }
}
