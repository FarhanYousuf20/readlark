// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.R

/**
 * RD1-scan's banner: "This page is a scan, so it can't be read aloud yet." in bold, then "Playback
 * skips to page {n}." when a later page has text (F07).
 */
@Composable
fun scanPageBanner(page: ScanPage): AnnotatedString {
    val lead = stringResource(R.string.scan_banner_lead)
    val rest = page.nextTextPage?.let { stringResource(R.string.scan_banner_rest, it) }
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(lead) }
        if (rest != null) {
            append(" ")
            append(rest)
        }
    }
}
