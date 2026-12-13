// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import com.publicshare.readlark.diagnostics.DiagnosticsLog
import com.publicshare.readlark.guard
import com.publicshare.readlark.navigation.AppEvents
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ImportScopeModule {
    /** One handler for the process, so a share that arrives while the activity restarts is not lost. */
    @Provides
    @Singleton
    fun incomingShareHandler(
        importer: PdfImporter,
        pasteDraft: PasteDraft,
        events: AppEvents,
        samples: SampleBook,
        diagnostics: DiagnosticsLog,
    ): IncomingShareHandler = IncomingShareHandler(
        importer,
        pasteDraft,
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + diagnostics.guard("import")),
        events,
        samples,
    )
}
