// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments

import com.publicshare.readlark.segments.index.EngineCapabilityDao
import com.publicshare.readlark.segments.index.EngineCapabilityEntity

/**
 * Measured voice speed (A3 `EngineCapability`, ARCHITECTURE §11.3): R_cool per engine, model and
 * render band. The speed sheet's tiers come from it (I8). A model update has a new fingerprint, so
 * it is measured afresh.
 */
interface CapabilityStore {
    suspend fun rCool(engineId: String, fingerprint: String, bandTenths: Int): Double?

    suspend fun save(engineId: String, fingerprint: String, bandTenths: Int, rCool: Double)

    /** The newest rate for [engineId], whatever model it was measured with (VO1 before an engine starts). */
    suspend fun latest(engineId: String, bandTenths: Int): Double? = null
}

class EngineCapabilities(
    private val dao: EngineCapabilityDao,
    private val appVersionCode: Long,
    private val now: () -> Long = System::currentTimeMillis,
) : CapabilityStore {
    override suspend fun rCool(engineId: String, fingerprint: String, bandTenths: Int): Double? =
        dao.forEngine(engineId, fingerprint).firstOrNull { it.renderBandTenths == bandTenths }?.rCool?.toDouble()

    override suspend fun latest(engineId: String, bandTenths: Int): Double? =
        dao.latest(engineId, bandTenths)?.rCool?.toDouble()

    override suspend fun save(engineId: String, fingerprint: String, bandTenths: Int, rCool: Double) {
        dao.upsert(EngineCapabilityEntity(engineId, bandTenths, fingerprint, rCool.toFloat(), now(), appVersionCode))
    }
}
