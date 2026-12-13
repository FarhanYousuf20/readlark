// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import com.publicshare.readlark.diagnostics.DiagnosticsLog
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.publicshare.readlark.data.extract.ExtractDao
import com.publicshare.readlark.data.extract.ExtractDatabase
import com.publicshare.readlark.data.extract.PageDao
import com.publicshare.readlark.data.library.BookPrefsDao
import com.publicshare.readlark.data.library.LibraryDao
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.PositionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Singleton

/** The databases and DataStore, one instance each (A3). */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** Backed up, so no destructive fallback: a missing migration must fail, not wipe the library (M1). */
    @Provides
    @Singleton
    fun libraryDatabase(@ApplicationContext context: Context, storage: AppStorage): LibraryDatabase =
        Room.databaseBuilder(context, LibraryDatabase::class.java, storage.libraryDb.absolutePath).build()

    @Provides
    fun libraryDao(db: LibraryDatabase): LibraryDao = db.library()

    /** F10's private ring log, `noBackupFilesDir/diag/` (A3): never backed up, never book data. */
    @Provides
    @Singleton
    fun diagnosticsLog(storage: AppStorage): DiagnosticsLog = DiagnosticsLog(storage.diagnosticsDir)

    @Provides
    fun positionDao(db: LibraryDatabase): PositionDao = db.positions()

    @Provides
    fun bookPrefsDao(db: LibraryDatabase): BookPrefsDao = db.prefs()

    /** A cache: a schema change drops it and it is rebuilt from the PDF. */
    @Provides
    @Singleton
    fun extractDatabase(@ApplicationContext context: Context, storage: AppStorage): ExtractDatabase =
        Room.databaseBuilder(context, ExtractDatabase::class.java, storage.extractDb.absolutePath)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun extractDao(db: ExtractDatabase): ExtractDao = db.extract()

    @Provides
    fun pageDao(db: ExtractDatabase): PageDao = db.pages()

    /** Wall time for import and open dates (UTC epoch ms, A3); tests use the :testing FakeClock. */
    @Provides
    fun clock(): Clock = Clock.systemUTC()

    /** A damaged settings file reads as the defaults (A3: "if lost, defaults return"). */
    @Provides
    @Singleton
    fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile(AppStorage.SETTINGS_STORE) },
        )
}
