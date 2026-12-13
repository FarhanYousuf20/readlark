// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import com.publicshare.readlark.playback.ErrorGuard
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.Links
import com.publicshare.readlark.R
import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.diagnostics.LogEntry
import com.publicshare.readlark.navigation.AppEvent
import com.publicshare.readlark.navigation.AppEvents
import com.publicshare.readlark.navigation.DiagnosticsModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * ST3 on the real ring log (F10, P4-14a): the last 7 days grouped by day, each event in plain words
 * with its numbers. Share writes the log with a short header to a cache file and opens the system
 * share sheet with a link to report a problem; nothing is sent by the app. Clear deletes it at once.
 */
@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val log: DiagnosticsLog,
    private val events: AppEvents,
    @ApplicationContext private val context: Context,
) : ViewModel(), DiagnosticsModel {
    private val _state = MutableStateFlow(DiagnosticsUiState(emptyList(), 0.0, 0))
    override val state: StateFlow<DiagnosticsUiState> = _state

    init {
        viewModelScope.launch { refresh() }
    }

    override fun onShare() {
        if (_state.value.sharing) return
        _state.update { it.copy(sharing = true) }
        viewModelScope.launch {
            // A full disk, or no app to share with: logged, and the button is ready again (crash and ANR audit).
            runCatching { share() }.onFailure {
                log.log(ErrorGuard.EVENT, "area" to "diagnostics_share", "error" to ErrorGuard.name(it))
            }
            _state.update { it.copy(sharing = false) }
        }
    }

    private suspend fun share() {
        run {
            val file = withContext(Dispatchers.IO) {
                log.flush()
                File(context.cacheDir, SHARE_DIR).apply { mkdirs() }.resolve(SHARE_FILE).apply {
                    writeText(log.export(header()))
                }
            }
            val uri = FileProvider.getUriForFile(context, context.packageName + PROVIDER, file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.diagnostics_share_text, Links.NEW_ISSUE))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val chooser = Intent.createChooser(send, context.getString(R.string.action_share_diagnostics))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    override fun onClear() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                log.flush()
                log.clear()
            }
            refresh()
            events.send(AppEvent.Snackbar(R.string.diagnostics_cleared))
        }
    }

    private suspend fun refresh() {
        val (entries, bytes) = withContext(Dispatchers.IO) {
            log.flush()
            log.entries() to log.sizeBytes()
        }
        val days = withContext(Dispatchers.Default) { days(entries) } // up to 5 MB of lines to format
        _state.value = DiagnosticsUiState(days, bytes / MB, entries.size)
    }

    private fun days(entries: List<LogEntry>): List<LogDay> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        return entries.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.map { (day, list) ->
            LogDay(dayLabel(day, today), list.map(::line))
        }
    }

    private fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
        today -> context.getString(R.string.date_today).replaceFirstChar(Char::uppercaseChar)
        today.minusDays(1) -> context.getString(R.string.date_yesterday).replaceFirstChar(Char::uppercaseChar)
        else -> day.format(DateTimeFormatter.ofPattern("d MMM"))
    }

    private fun line(entry: LogEntry): LogLine = LogLine(
        time = Instant.ofEpochMilli(entry.at).atZone(ZoneId.systemDefault()).format(CLOCK),
        event = DiagnosticsWords.event(context, entry.event),
        detail = entry.props.entries.joinToString(" · ") { (k, v) -> "${k.replace('_', ' ')} $v" },
    )

    /** App version, phone model, Android version and ABI: what a report needs (F10), nothing about books. */
    private fun header(): List<String> {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return listOf(
            context.getString(R.string.diagnostics_header),
            "App: ${info.versionName} (${info.longVersionCode})",
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL}",
            "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "ABI: ${Build.SUPPORTED_ABIS.joinToString()}",
        )
    }

    companion object {
        /** `cacheDir/share/`: the only folder the FileProvider serves; emptied at each start. */
        const val SHARE_DIR = "share"
        const val SHARE_FILE = "readlark-diagnostics.txt"
        private const val PROVIDER = ".files"
        private const val MB = 1_048_576.0
        private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/** ST3's plain words for each logged event (F10). */
object DiagnosticsWords {
    fun event(context: Context, event: String): String = context.getString(
        when (event) {
            "book_loaded" -> R.string.diag_event_book_loaded
            "first_audio" -> R.string.diag_event_first_audio
            "playback_stall" -> R.string.diag_event_playback_stall
            "minute" -> R.string.diag_event_minute
            "speed_change" -> R.string.diag_event_speed_change
            "thermal" -> R.string.diag_event_thermal
            "sleep_timer" -> R.string.diag_event_sleep_timer
            "cache_evict" -> R.string.diag_event_cache_evict
            "error_shown" -> R.string.diag_event_error_shown
            "import_result" -> R.string.diag_event_import_result
            else -> R.string.diag_event_other
        },
    )
}
