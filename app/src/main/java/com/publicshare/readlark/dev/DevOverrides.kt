// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.dev

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the debug demo menu can override (P1-08). App code reads it where each feature is built:
 * the synthesizer factory, the thermal monitor, the engine gate, the extraction cache and the
 * clock. Release builds bind [None], so nothing can change; the menu itself exists only in debug.
 */
interface DevOverrides {
    val state: StateFlow<DevOverrideState>

    object None : DevOverrides {
        override val state: StateFlow<DevOverrideState> = MutableStateFlow(DevOverrideState()).asStateFlow()
    }
}

/** Every field's default means "use the real thing". */
data class DevOverrideState(
    /** Use FakeSynthesizer behaviour at this real-time factor R instead of a real engine. */
    val fakeSynthRealTimeFactor: Double? = null,
    /** A `PowerManager.THERMAL_STATUS_*` value to report instead of the phone's own. */
    val thermalStatus: Int? = null,
    /** Behave as a 32-bit phone: the natural voice is unavailable (E-DL-05). */
    val force32Bit: Boolean = false,
    /** Behave as a low-RAM phone for the engine gate. */
    val forceLowRam: Boolean = false,
    /** Behave as a phone with no GPU the delegate can use: Kokoro is not compatible (E-DL-05). */
    val forceNoGpu: Boolean = false,
    /** MediaPipe's `targetBucket` for natural voices instead of the built-in one (a speed measurement). */
    val kokoroTargetBucket: Int? = null,
    /** Added to `pipelineVersion`, so cached extractions and segments look stale. */
    val pipelineVersionBump: Int = 0,
    /** Added to elapsed time ("skip ahead"); today only the sleep timer's clock reads it (UF9). */
    val clockOffsetMillis: Long = 0,
    /** An IANA zone id to use instead of the phone's. */
    val zoneId: String? = null,
    /** Every page render fails (F07-AT08: the page error, Try again, audio unaffected). */
    val failPageRenders: Boolean = false,
    /** Every natural-voice call fails as a crash (F05-AT07: the ladder steps down once). */
    val naturalVoiceCrashes: Boolean = false,
    /**
     * The URLs the voice downloads use instead of the manifest's (F11-AT06: the e2e tests' mirror on
     * 127.0.0.1, which only debug builds may reach). Null: the pinned hosts.
     */
    val voiceMirrors: List<String>? = null,
)
