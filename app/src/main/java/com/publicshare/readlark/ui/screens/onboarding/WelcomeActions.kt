// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

import com.publicshare.readlark.ui.components.SCREEN_TITLE_TAG
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.ComponentDimens
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.FeaturePill
import com.publicshare.readlark.ui.components.OutlineButton
import com.publicshare.readlark.ui.components.PrimaryButton
import com.publicshare.readlark.ui.components.WaveformArt
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Dimens
import com.publicshare.readlark.ui.theme.QuoteTextStyle
import com.publicshare.readlark.ui.theme.Spacing

/** ON1 events: Add a PDF opens Android's picker; Try the sample opens the bundled book (F11). */
@Immutable
data class WelcomeActions(val onAddPdf: () -> Unit = {}, val onTrySample: () -> Unit = {})

/**
 * ON1 Welcome (F11 step 1): what the app does and the privacy promise, asking nothing. A `deep`
 * hero (the name, a still waveform, a sentence lit as the Reader lights it), the headline in
 * `display`, the promise, three feature pills, then Add a PDF and Try the sample. TalkBack hears
 * the heading, the promise and the two buttons; the hero is decoration. The words scroll at large
 * text; the buttons stay at the bottom.
 */
@Composable
fun WelcomeScreen(actions: WelcomeActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    ContentColumn(modifier.fillMaxSize().background(colors.background), Modifier.fillMaxHeight()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Hero()
            Column(Modifier.padding(start = Spacing.space6, end = Spacing.space6, top = Spacing.space6)) {
                Text(
                    stringResource(R.string.welcome_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.onBackground,
                    // The screen's title for TalkBack and for the e2e tests (ON1 has no app bar).
                    modifier = Modifier.semantics { heading() }.testTag(SCREEN_TITLE_TAG),
                )
                Text(
                    stringResource(R.string.welcome_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.space2),
                )
                FlowRow(
                    Modifier.padding(top = Spacing.space4),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                ) {
                    FeaturePill(AppIcon.GraphicEq, stringResource(R.string.welcome_tag_offline))
                    FeaturePill(AppIcon.Bookmark, stringResource(R.string.welcome_tag_resume))
                    FeaturePill(AppIcon.Lock, stringResource(R.string.welcome_tag_private))
                }
            }
        }
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(
                    start = Spacing.space6,
                    end = Spacing.space6,
                    top = Spacing.space4,
                    bottom = Spacing.space4 + Spacing.space1,
                ),
            verticalArrangement = Arrangement.spacedBy(Spacing.space3),
        ) {
            PrimaryButton(
                stringResource(R.string.action_add_a_pdf),
                actions.onAddPdf,
                Modifier.fillMaxWidth(),
                icon = AppIcon.Add,
            )
            OutlineButton(stringResource(R.string.action_try_sample), actions.onTrySample, Modifier.fillMaxWidth())
        }
    }
}

/** The `deep` hero with rounded bottom corners, under the status bar. Decorative for TalkBack. */
@Composable
private fun Hero() {
    val onDeep = AppTheme.extended.onDeep
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                AppTheme.extended.deep,
                RoundedCornerShape(bottomStart = Dimens.sheetRadius, bottomEnd = Dimens.sheetRadius),
            )
            .statusBarsPadding()
            .padding(
                start = Spacing.space6,
                end = Spacing.space6,
                top = Spacing.space4 + Spacing.space1,
                bottom = Spacing.space6 + Spacing.space1,
            )
            .clearAndSetSemantics {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.space2),
        ) {
            Icon(painterResource(AppIcon.Headphones.res), null, Modifier.size(ComponentDimens.iconList), tint = onDeep)
            Text(stringResource(R.string.welcome_brand), style = MaterialTheme.typography.labelLarge, color = onDeep)
        }
        WaveformArt(Modifier.padding(top = Spacing.space6))
        Quote(Modifier.padding(top = Spacing.space4 + Spacing.space1))
    }
}

/** The example sentence, lit in `coral` as the Reader lights the spoken one. */
@Composable
private fun Quote(modifier: Modifier) {
    val onDeep = AppTheme.extended.onDeep
    val text = buildAnnotatedString {
        append(stringResource(R.string.welcome_quote_before))
        append(' ')
        withStyle(SpanStyle(background = AppTheme.extended.coral, color = AppTheme.extended.onCoral)) {
            append(stringResource(R.string.welcome_quote_spoken))
        }
    }
    Text(
        text,
        style = QuoteTextStyle,
        color = onDeep,
        modifier = modifier
            .fillMaxWidth()
            .background(onDeep.copy(alpha = QUOTE_GROUND_ALPHA), MaterialTheme.shapes.large)
            .padding(Spacing.space4),
    )
}

private const val QUOTE_GROUND_ALPHA = 0.08f // .quote: on-deep at 8%
