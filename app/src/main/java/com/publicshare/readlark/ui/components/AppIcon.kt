// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

import androidx.annotation.DrawableRes
import com.publicshare.readlark.R

/**
 * Every icon the app uses: Material Symbols Rounded, listed in design/DESIGN_SYSTEM.md › Iconography
 * (source and checksums in third_party/material-symbols/). Use these, never another icon source.
 * [symbol] is the Material Symbols name. Only the player's play and pause are filled.
 */
enum class AppIcon(val symbol: String, @param:DrawableRes val res: Int) {
    PlayArrowFilled("play_arrow", R.drawable.ic_play_arrow_filled),
    PauseFilled("pause", R.drawable.ic_pause_filled),
    ArrowBack("arrow_back", R.drawable.ic_arrow_back),
    MoreVert("more_vert", R.drawable.ic_more_vert),
    Settings("settings", R.drawable.ic_settings),
    Add("add", R.drawable.ic_add),
    Close("close", R.drawable.ic_close),
    Check("check", R.drawable.ic_check),
    ChevronRight("chevron_right", R.drawable.ic_chevron_right),
    Search("search", R.drawable.ic_search),
    Edit("edit", R.drawable.ic_edit),
    Delete("delete", R.drawable.ic_delete),
    Share("share", R.drawable.ic_share),
    GraphicEq("graphic_eq", R.drawable.ic_graphic_eq),
    Headphones("headphones", R.drawable.ic_headphones),
    Description("description", R.drawable.ic_description),
    Notes("notes", R.drawable.ic_notes),
    SkipPrevious("skip_previous", R.drawable.ic_skip_previous),
    SkipNext("skip_next", R.drawable.ic_skip_next),
    Replay30("replay_30", R.drawable.ic_replay_30),
    Forward30("forward_30", R.drawable.ic_forward_30),
    Replay("replay", R.drawable.ic_replay),
    Bedtime("bedtime", R.drawable.ic_bedtime),
    FormatListBulleted("format_list_bulleted", R.drawable.ic_format_list_bulleted),
    Download("download", R.drawable.ic_download),
    Schedule("schedule", R.drawable.ic_schedule),
    Thermostat("thermostat", R.drawable.ic_thermostat),
    Error("error", R.drawable.ic_error),
    Info("info", R.drawable.ic_info),
    Folder("folder", R.drawable.ic_folder),
    ContentPaste("content_paste", R.drawable.ic_content_paste),
    Bookmark("bookmark", R.drawable.ic_bookmark),
    Lock("lock", R.drawable.ic_lock),
    Shield("shield", R.drawable.ic_shield),
    Wifi("wifi", R.drawable.ic_wifi),
    Favorite("favorite", R.drawable.ic_favorite),
    Code("code", R.drawable.ic_code),
    MenuBook("menu_book", R.drawable.ic_menu_book),
}
