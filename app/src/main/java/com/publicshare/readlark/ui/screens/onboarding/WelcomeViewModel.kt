// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.screens.onboarding

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.publicshare.readlark.data.settings.SettingsStore
import com.publicshare.readlark.importing.IncomingShareHandler
import com.publicshare.readlark.navigation.WelcomeModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ON1 on real data (F11, P4-15). Leaving it by either button ends first run (owner, 6 Dec 2026): a
 * cancelled picker lands on the empty Library, and ON1 never comes back (F11-AT03). A picked PDF or
 * the sample imports through the same path as the Library's, and the Reader opens when page 1 is
 * ready (F01).
 */
@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val shares: IncomingShareHandler,
) : ViewModel(), WelcomeModel {
    override fun onLeave() {
        viewModelScope.launch { settings.update { it.copy(firstRunDone = true) } }
    }

    override fun onPicked(uri: Uri) = shares.importPicked(uri)

    override fun onTrySample() {
        onLeave()
        shares.importSample()
    }
}
