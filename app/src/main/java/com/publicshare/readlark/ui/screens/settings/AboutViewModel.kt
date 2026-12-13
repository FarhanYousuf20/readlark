// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.Links
import com.publicshare.readlark.R
import com.publicshare.readlark.navigation.AboutModel
import com.publicshare.readlark.ui.LinkOpener
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * ST4 and ST5 on real data (F10, P4-14b): the app's version, the three links in the browser, and the
 * licences generated at build time. Opening About, Licences or a link is not logged (F10 Events).
 */
@HiltViewModel
class AboutViewModel @Inject constructor(
    private val links: LinkOpener,
    @ApplicationContext private val context: Context,
) : ViewModel(), AboutModel {
    override val version: String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    private val _licences = MutableStateFlow<List<LicenceEntry>>(emptyList())
    override val licences: StateFlow<List<LicenceEntry>> = _licences

    init {
        viewModelScope.launch {
            _licences.value = withContext(Dispatchers.IO) {
                val json = context.resources.openRawResource(R.raw.aboutlibraries).use { it.reader().readText() }
                LicenceCatalog.parse(json)
            }
        }
    }

    override fun onSource() = links.open(Links.SOURCE)

    override fun onPrivacy() = links.open(Links.PRIVACY)

    override fun onSupport() = links.open(Links.DONATE)
}
