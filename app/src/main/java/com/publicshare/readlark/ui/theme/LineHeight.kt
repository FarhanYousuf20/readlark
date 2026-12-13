// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle

/**
 * Keeps the half-leading above the first line and below the last, as CSS does, so blocks space as
 * drawn: the reflow text (RD2) and list rows with a title over a caption (58 dp, not 56).
 */
fun TextStyle.untrimmed(): TextStyle =
    copy(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
