// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.library

import com.publicshare.readlark.data.settings.ReadingMode
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** A3 `Document.sourceType` (`EPUB` reserved). */
enum class SourceType { PDF, PASTE }

/** A3 `Document.fileState`: the copy is there, missing after a restore, or a link to a file over 200 MB. */
enum class FileState { PRESENT, MISSING, LINKED }

/**
 * One document (A3). [docSha] is the SHA-256 of the PDF bytes, or of the NFKC UTF-8 text for a
 * paste. [title] is personal data: it never leaves the phone or enters a log. Times are UTC epoch
 * ms; a new document's [lastOpenedAt] is its import time, so the library sorts it first.
 */
@Entity(
    tableName = "document",
    indices = [Index(value = ["lastOpenedAt"], orders = [Index.Order.DESC])],
)
data class DocumentEntity(
    @PrimaryKey val docSha: String,
    val title: String,
    val sourceType: SourceType,
    val pageCount: Int,
    val byteSize: Long,
    val fileState: FileState,
    val linkedUri: String?,
    val importedAt: Long,
    val lastOpenedAt: Long,
    /** F04: this book's speed in tenths (5–30); null = the app default (library.db v2, A3). */
    val speedTenths: Int? = null,
    /** F07: Page or Text view for this book; null = the app setting (library.db v3, A3). */
    val readingMode: ReadingMode? = null,
)

/**
 * Where listening stopped (A3): the PDF anchor ([page], [charOffset]) that survives text-rule
 * changes, the [pipelineVersion] it was saved under (a mismatch snaps to the nearest unit), and
 * [progressPermille] for the library bar. Deleted with its document.
 */
@Entity(
    tableName = "reading_position",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["docSha"],
            childColumns = ["docSha"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReadingPositionEntity(
    @PrimaryKey val docSha: String,
    val page: Int,
    val charOffset: Int,
    val pipelineVersion: Int,
    val progressPermille: Int,
    val updatedAt: Long,
)

/** A document with its position, if it has been listened to. */
data class DocumentWithPosition(
    @Embedded val document: DocumentEntity,
    @Relation(parentColumn = "docSha", entityColumn = "docSha")
    val position: ReadingPositionEntity?,
)
