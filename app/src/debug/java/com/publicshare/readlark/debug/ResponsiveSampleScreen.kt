// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.preview.ScreenPreviews
import com.publicshare.readlark.ui.theme.AudioReaderTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.Spacing

/** P1-04's sample: the text styles a real screen uses, inside a [ContentColumn]. Debug only. */
@Composable
fun ResponsiveSampleScreen(modifier: Modifier = Modifier) {
    ContentColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .testTag(SCROLL_TAG),
        contentModifier = Modifier.testTag(CONTENT_TAG).padding(Dimens.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.space4),
    ) {
        val ink = MaterialTheme.colorScheme.onBackground
        Text(
            stringResource(R.string.debug_sample_title),
            style = MaterialTheme.typography.titleLarge,
            color = ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.debug_sample_heading), style = MaterialTheme.typography.displaySmall, color = ink)
        Text(
            stringResource(R.string.debug_sample_meta),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.debug_sample_body), style = MaterialTheme.typography.bodyLarge, color = ink)
        Button(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.targetMin)) {
            Text(stringResource(R.string.debug_sample_action), style = MaterialTheme.typography.labelLarge)
        }
        Text(
            stringResource(R.string.debug_sample_caption),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

const val SCROLL_TAG = "responsive-sample:scroll"
const val CONTENT_TAG = "responsive-sample:content"

@ScreenPreviews
@Composable
private fun ResponsiveSamplePreview() {
    AudioReaderTheme { ResponsiveSampleScreen() }
}
