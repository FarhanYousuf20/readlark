// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** P4-01, I9: nothing the app depends on is in cacheDir; only library.db sits where backups look. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStorageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val storage = AppStorage(context)

    private fun File.isUnder(dir: File) = canonicalPath.startsWith(dir.canonicalPath + File.separator)

    @Test fun everyLocalOnlyStoreIsInNoBackupFilesDir() {
        val local = with(storage) {
            listOf(extractDb, libraryDir, segmentsDir, modelsDir, enginesDir, diagnosticsDir)
        }
        local.forEach { assertEquals(it.path, true, it.isUnder(context.noBackupFilesDir)) }
    }

    @Test fun theLibraryDatabaseIsInTheBackedUpDatabaseDir() {
        assertEquals(context.getDatabasePath("library.db").canonicalPath, storage.libraryDb.canonicalPath)
    }

    @Test fun nothingIsInCacheDir() {
        listOf(storage.libraryDb, storage.extractDb, storage.libraryDir, storage.segmentsDir, storage.modelsDir)
            .forEach { assertFalse(it.path, it.isUnder(context.cacheDir)) }
    }
}
