// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments.index

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A3 `Segment.state`. */
enum class SegmentState { PENDING, READY }

/** A3 `Segment.timingSource`: unit boundaries from the engine, or estimated. */
enum class TimingSource { ENGINE, ESTIMATED }

/** A3 `InstalledModel.source`. */
enum class ModelSourceKind { GITHUB, HF, PAD }

/**
 * One rendered segment (A3). [segmentKey] is the SHA-256 of the length-prefixed docSha, textHash,
 * voiceId, renderBand, modelFingerprint, pipelineVersion and renderVersion (ARCHITECTURE §8.3).
 * Speeds and bands are integer tenths; durations in microseconds; sizes in bytes.
 */
@Entity(
    tableName = "segment",
    indices = [Index("docSha"), Index("lastAccessAt")],
)
data class SegmentEntity(
    @PrimaryKey val segmentKey: String,
    val docSha: String,
    val voiceId: String,
    val renderBandTenths: Int,
    val state: SegmentState,
    val sizeBytes: Long,
    val durationUs: Long,
    val crc32: Long,
    val timingSource: TimingSource,
    val lastAccessAt: Long,
)

/** A downloaded voice model (A3), stored in `noBackupFilesDir/models/<sha>/`. */
@Entity(tableName = "installed_model")
data class InstalledModelEntity(
    @PrimaryKey val sha256: String,
    val voiceId: String,
    val fileName: String,
    val sizeBytes: Long,
    val installedAt: Long,
    val source: ModelSourceKind,
)

/** A measured real-time factor R for an engine at a render band (A3; ARCHITECTURE §11.3). */
@Entity(tableName = "engine_capability", primaryKeys = ["engineId", "renderBandTenths", "modelFingerprint"])
data class EngineCapabilityEntity(
    val engineId: String,
    val renderBandTenths: Int,
    val modelFingerprint: String,
    val rCool: Float,
    val measuredAt: Long,
    val appVersionCode: Long,
)
