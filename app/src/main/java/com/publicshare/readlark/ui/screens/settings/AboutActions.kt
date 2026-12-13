// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.publicshare.readlark.R
import com.publicshare.readlark.ui.components.AppIcon
import com.publicshare.readlark.ui.components.AppMark
import com.publicshare.readlark.ui.components.AppTopBar
import com.publicshare.readlark.ui.components.ContentColumn
import com.publicshare.readlark.ui.components.NavRow
import com.publicshare.readlark.ui.theme.AppTheme
import com.publicshare.readlark.ui.theme.Spacing

/**
 * ST4 About events. Source code, Privacy policy and Support the project open the browser with
 * `ACTION_VIEW` (no web view; without a browser the caller shows E "No browser found to open this
 * link."). Licences opens ST5. None of them is logged (F10).
 */
@Immutable
data class AboutActions(
    val onBack: () -> Unit = {},
    val onSource: () -> Unit = {},
    val onPrivacy: () -> Unit = {},
    val onLicences: () -> Unit = {},
    val onSupport: () -> Unit = {},
)

/**
 * ST4 About (F10): the app's card on `deep` (mark, name, "Version {x.y.z} · free and open
 * source"), then Source code, Privacy policy, Licences and the optional Support the project.
 */
@Composable
fun AboutScreen(version: String, actions: AboutActions, modifier: Modifier = Modifier) {
    ContentColumn(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Modifier.fillMaxHeight()) {
        AppTopBar(stringResource(R.string.about_title), onBack = actions.onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            AppCard(version)
            Column(Modifier.padding(top = Spacing.space3)) {
                NavRow(
                    AppIcon.Code,
                    stringResource(R.string.about_source),
                    actions.onSource,
                    supporting = stringResource(R.string.about_source_detail),
                )
                NavRow(
                    AppIcon.Shield,
                    stringResource(R.string.about_privacy),
                    actions.onPrivacy,
                    supporting = stringResource(R.string.about_privacy_detail),
                )
                NavRow(AppIcon.MenuBook, stringResource(R.string.about_licences), actions.onLicences)
                NavRow(
                    AppIcon.Favorite,
                    stringResource(R.string.about_support),
                    actions.onSupport,
                    supporting = stringResource(R.string.about_support_detail),
                )
            }
        }
    }
}

/** The `deep` card (player card ground and corners), 20 dp padding, the mark 16 dp from the words. */
@Composable
private fun AppCard(version: String) {
    val onDeep = AppTheme.extended.onDeep
    Surface(
        Modifier
            .fillMaxWidth()
            .padding(start = Spacing.space4, end = Spacing.space4, top = Spacing.space2)
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.extraLarge,
        color = AppTheme.extended.deep,
    ) {
        Row(
            Modifier.padding(Spacing.space4 + Spacing.space1),
            horizontalArrangement = Arrangement.spacedBy(Spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppMark()
            Column {
                Text(
                    stringResource(R.string.about_app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = onDeep,
                )
                Text(
                    stringResource(R.string.about_version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = onDeep.copy(alpha = VERSION_ALPHA),
                )
            }
        }
    }
}

private const val VERSION_ALPHA = 0.85f // the mockup's opacity .85 on `on-deep`
