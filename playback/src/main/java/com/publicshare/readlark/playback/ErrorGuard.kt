// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

import kotlinx.coroutines.CoroutineExceptionHandler
import java.util.Locale

/**
 * The last line of defence for a long-lived coroutine scope (crash and ANR audit, 9 Dec 2026): an
 * exception nothing else caught is logged as one diagnostics line, `error_caught`, with the [area]
 * and the exception's class only (never its message, which may hold a path or text: CLAUDE.md 3),
 * instead of killing the process. Each known failure is still handled where it happens; this is for
 * the ones nobody foresaw. The guard never throws, even if logging fails.
 */
object ErrorGuard {
    const val EVENT = "error_caught"

    /** A handler for scopes in [area] that reports through [log] (event, area, exception class). */
    fun handler(area: String, log: (event: String, area: String, error: String) -> Unit): CoroutineExceptionHandler =
        CoroutineExceptionHandler { _, error ->
            runCatching { log(EVENT, area, name(error)) }
        }

    /**
     * [error]'s class as diagnostics keeps it: lower case, as the log's tokens must be, or every name
     * would show as "redacted" (audit DS-14). A class name is never book data.
     */
    fun name(error: Throwable): String =
        error.javaClass.simpleName.lowercase(Locale.ROOT).take(MAX_NAME).ifEmpty { "throwable" }

    private const val MAX_NAME = 40
}
