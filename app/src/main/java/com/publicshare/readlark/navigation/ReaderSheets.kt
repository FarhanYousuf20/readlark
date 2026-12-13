// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.compose.runtime.getValue
import com.publicshare.readlark.ui.screens.player.SleepTimerEvents
import com.publicshare.readlark.ui.screens.player.SleepTimerSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import com.publicshare.readlark.ui.screens.player.SpeedSheet
import com.publicshare.readlark.ui.screens.player.SpeedSheetEvents
import com.publicshare.readlark.ui.components.TEXT_SIZE_DEFAULT
import com.publicshare.readlark.ui.screens.reader.TextSizeEvents
import com.publicshare.readlark.ui.screens.reader.TextSizeSheet

/** The speed sheet (P4-09) and the text size sheet (RD2) on real data; the rest as before. */
@Composable
internal fun ReaderSheets(
    open: SheetRoute?,
    reader: ReaderModel,
    book: ReaderTextModel,
    textSize: Int,
    onChange: (SheetRoute?) -> Unit,
) {
    val speed by reader.speed.collectAsState()
    val speedState = speed
    when {
        open == SheetRoute.Speed && speedState != null -> SpeedSheet(
            speedState,
            SpeedSheetEvents(
                onSpeed = reader::onSpeed,
                onUseForAll = reader::onUseSpeedForAll,
                onDone = { onChange(null) },
            ),
        )
        open == SheetRoute.TextSize -> TextSizeSheet(
            textSize,
            TextSizeEvents(
                onSize = book::onTextSize,
                onReset = { book.onTextSize(TEXT_SIZE_DEFAULT) },
                onDone = { onChange(null) },
            ),
        )
        open == SheetRoute.SleepTimer -> SleepTimerSheetFor(onChange)
        else -> SheetHost(open, onChange)
    }
}

/** PL4 on the real timer (F08): a preset starts it and the sheet shows it running; Done closes. */
@Composable
private fun SleepTimerSheetFor(onChange: (SheetRoute?) -> Unit) {
    val timer = LocalScreenModels.current.sleepTimer()
    val state by timer.state.collectAsState()
    SleepTimerSheet(
        state,
        SleepTimerEvents(
            onPreset = timer::onPreset,
            onExtend = timer::onExtend,
            onTurnOff = timer::onTurnOff,
            onDismiss = { onChange(null) },
        ),
    )
}
