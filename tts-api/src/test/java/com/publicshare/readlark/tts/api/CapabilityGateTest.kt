// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * U21: not 64-bit, or under the RAM threshold, means the system voice only. Kokoro runs only on the
 * GPU (owner, 8 Dec 2026), so it also needs OpenGL ES 3.1; Phonon does not.
 */
class CapabilityGateTest {
    private val gb = 1024L * 1024 * 1024
    private val es30 = 0x0003_0000
    private val es31 = 0x0003_0001
    private val es32 = 0x0003_0002

    private data class Row(val is64: Boolean, val ramGb: Long, val gles: Int, val natural: Boolean, val kokoro: Boolean)

    @Test fun u21TheGate() {
        val rows = listOf(
            Row(is64 = false, ramGb = 12, gles = es32, natural = false, kokoro = false), // 32-bit userspace
            Row(is64 = true, ramGb = 2, gles = es32, natural = false, kokoro = false),
            Row(is64 = true, ramGb = 3, gles = es31, natural = true, kokoro = true),
            Row(is64 = true, ramGb = 4, gles = es32, natural = true, kokoro = true),
            Row(is64 = true, ramGb = 12, gles = es30, natural = true, kokoro = false), // no GPU compute
        )
        rows.forEach { row ->
            assertEquals("$row", row.natural, CapabilityGate.naturalVoices(row.is64, row.ramGb * gb))
            assertEquals("$row", row.kokoro, CapabilityGate.kokoro(row.is64, row.ramGb * gb, row.gles))
        }
    }
}
