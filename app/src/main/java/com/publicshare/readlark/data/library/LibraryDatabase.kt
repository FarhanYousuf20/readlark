// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.library

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * `library.db` (A3): the documents and their reading positions. Backed up (I9), so every schema
 * change needs a migration and a test (M1); schemas are exported to `app/schemas/`.
 */
@Database(
    entities = [DocumentEntity::class, ReadingPositionEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // v2 (P4-09): Document.speedTenths, nullable, so old rows keep the default
        AutoMigration(from = 2, to = 3), // v3 (P4-10): Document.readingMode, nullable, so old rows keep the setting
    ],
)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao

    abstract fun positions(): PositionDao

    abstract fun prefs(): BookPrefsDao
}
