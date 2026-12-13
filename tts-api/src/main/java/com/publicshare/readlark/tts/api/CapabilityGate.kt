// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.tts.api

/**
 * ARCHITECTURE §11.2's capability gate, the one rule F05 (Voices) and F11 (the ON2 offer) share.
 * MediaPipe ships `arm64-v8a` native code only, so a natural voice needs 64-bit userspace and enough
 * RAM. Kokoro runs only on the GPU (owner, 8 Dec 2026: on the CPU it does not sound good), so it also
 * needs a GPU the delegate can use. Phones that fail get E-DL-05 and no Download.
 */
object CapabilityGate {
    private const val GIB = 1024L * 1024 * 1024

    /** [A] §11.2: under 3 GB, the system voice only. */
    const val MIN_RAM_BYTES = 3 * GIB

    /** OpenGL ES 3.1, as `ConfigurationInfo.reqGlEsVersion` packs it: the GPU delegate's compute shaders. */
    const val KOKORO_MIN_GLES = 0x0003_0001

    /** Any natural voice: 64-bit userspace and enough RAM. */
    fun naturalVoices(is64Bit: Boolean, totalRamBytes: Long): Boolean = is64Bit && totalRamBytes >= MIN_RAM_BYTES

    /** Kokoro, on the GPU only: the natural-voice gate and OpenGL ES 3.1 or newer. */
    fun kokoro(is64Bit: Boolean, totalRamBytes: Long, glEsVersion: Int): Boolean =
        naturalVoices(is64Bit, totalRamBytes) && glEsVersion >= KOKORO_MIN_GLES
}
