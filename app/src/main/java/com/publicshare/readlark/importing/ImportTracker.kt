// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/** A file being copied in, before it has a library row: LB2's "Adding…" row (F01). */
data class ActiveImport(val id: Long, val name: String?, val cancel: () -> Unit)

/** The imports still copying, for the Library to show as rows. In memory: a copy dies with the process. */
@Singleton
class ImportTracker @Inject constructor() {
    private val ids = AtomicLong()
    private val _active = MutableStateFlow<List<ActiveImport>>(emptyList())
    val active: StateFlow<List<ActiveImport>> = _active

    fun start(name: String?, cancel: () -> Unit): Long {
        val id = ids.incrementAndGet()
        _active.update { it + ActiveImport(id, name, cancel) }
        return id
    }

    fun finish(id: Long) = _active.update { list -> list.filterNot { it.id == id } }
}
