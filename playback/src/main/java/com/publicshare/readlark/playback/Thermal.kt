// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/** How hot the phone is, from `PowerManager.THERMAL_STATUS_*` (§12). LIGHT counts as NORMAL. */
enum class Heat {
    NORMAL,
    MODERATE,
    SEVERE,
    CRITICAL,

    /** EMERGENCY and SHUTDOWN. */
    EMERGENCY,
    ;

    companion object {
        // PowerManager.THERMAL_STATUS_NONE 0, LIGHT 1, MODERATE 2, SEVERE 3, CRITICAL 4, EMERGENCY 5, SHUTDOWN 6
        fun fromThermalStatus(status: Int): Heat = when {
            status <= STATUS_LIGHT -> NORMAL
            status == STATUS_MODERATE -> MODERATE
            status == STATUS_SEVERE -> SEVERE
            status == STATUS_CRITICAL -> CRITICAL
            else -> EMERGENCY
        }

        private const val STATUS_LIGHT = 1
        private const val STATUS_MODERATE = 2
        private const val STATUS_SEVERE = 3
        private const val STATUS_CRITICAL = 4
    }
}

/** What the phone tells playback about heat and power (the app reads it, §12). */
data class DeviceConditions(
    val heat: Heat = Heat.NORMAL,
    val charging: Boolean = false,
    val powerSave: Boolean = false,
)

/** How much the scheduler may synthesize (§5.4, §12). */
enum class Synthesis {
    /** Charging and cool: the rest of the loaded book too, at background priority. */
    CHAPTER,

    /** The §5.4 target. */
    NORMAL,

    /** SEVERE: only enough to stay above the low watermark. */
    LOW_WATERMARK_ONLY,

    /** CRITICAL and above: nothing; ready audio plays, then the player waits ("Cooling down…"). */
    STOP,
}

/** ARCHITECTURE §12's thermal ladder and battery rules, with F04's battery saver rule. */
object ThermalPolicy {
    fun synthesis(c: DeviceConditions): Synthesis = when {
        c.heat >= Heat.CRITICAL -> Synthesis.STOP
        c.heat == Heat.SEVERE -> Synthesis.LOW_WATERMARK_ONLY
        // MODERATE, and battery saver (F04: treated like MODERATE): no whole-chapter fill.
        c.heat == Heat.MODERATE || c.powerSave -> Synthesis.NORMAL
        c.charging -> Synthesis.CHAPTER
        else -> Synthesis.NORMAL
    }

    /** E-PLY-03 "Cooling down…" while the player waits. */
    fun cooling(c: DeviceConditions): Boolean = c.heat >= Heat.CRITICAL

    /** EMERGENCY and SHUTDOWN: hold even audio that is ready (§12 refinement). */
    fun holdsReadyAudio(c: DeviceConditions): Boolean = c.heat >= Heat.EMERGENCY
}

/**
 * §12's minSdk 28 gap (F04): API 28 has no thermal listener, so a measured rate below 70% of the
 * voice's R_cool for 60 s counts as SEVERE; it clears as soon as the rate is back. Feed it every
 * few seconds; [now] is monotonic milliseconds.
 */
class ThrottleGuess(private val now: () -> Long) {
    private var lowSince: Long? = null

    /** True while throttling is inferred from [rEwma] against [rCool] (null: not measured yet). */
    fun severe(rEwma: Double, rCool: Double?): Boolean {
        val low = rCool != null && rCool > 0 && rEwma < rCool * HOT_SHARE
        if (!low) {
            lowSince = null
            return false
        }
        val since = lowSince ?: now().also { lowSince = it }
        return now() - since >= SUSTAINED_MS
    }

    companion object {
        /** [A] F04: below this share of R_cool counts as throttled. */
        const val HOT_SHARE = 0.7

        /** [A] F04: for this long. */
        const val SUSTAINED_MS = 60_000L
    }
}
