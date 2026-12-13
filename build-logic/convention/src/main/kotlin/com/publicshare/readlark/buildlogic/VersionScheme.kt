// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

/**
 * ARCHITECTURE §15, TEST_STRATEGY U34: one versionCode scheme on every channel, `base x 10 + index`,
 * so moving between GitHub, F-Droid and Play at the same version is never a downgrade by accident,
 * and F-Droid's per-ABI APKs get distinct codes.
 *
 * - base comes from the version name: `major.minor.patch` gives `major x 10000 + minor x 100 + patch`.
 * - index: the universal APK [UNIVERSAL], each ABI's APK its [ABI_INDEX], the Play bundle [BUNDLE]
 *   (owner, 12 Dec 2026: above every APK, so a GitHub or F-Droid listener can move to Play at the same
 *   version).
 */
object VersionScheme {
    const val UNIVERSAL = 0
    const val BUNDLE = 9

    /** Every ABI the app ships, in a fixed order that never changes once released. */
    val ABI_INDEX: Map<String, Int> = linkedMapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86" to 3, "x86_64" to 4)

    private const val MAJOR = 10_000
    private const val MINOR = 100
    private const val MAX_PART = 99
    private const val MAX_MAJOR = 20_000 // keeps every code under Play's limit of 2,100,000,000
    private val NAME = Regex("""(\d+)\.(\d+)\.(\d+)""")

    /** The base for a version name such as `1.4.2`; fails on anything else. */
    fun base(versionName: String): Int {
        val (major, minor, patch) = requireNotNull(NAME.matchEntire(versionName)) {
            "readlark.versionName must be major.minor.patch, such as 1.0.0: $versionName"
        }.destructured.toList().map(String::toInt)
        require(minor <= MAX_PART && patch <= MAX_PART) { "minor and patch must be 0 to $MAX_PART: $versionName" }
        require(major < MAX_MAJOR) { "major must be under $MAX_MAJOR: $versionName" }
        return major * MAJOR + minor * MINOR + patch
    }

    /** The code for one artifact: [abi] null is the universal APK, or the Play bundle when [bundle]. */
    fun code(versionName: String, abi: String?, bundle: Boolean = false): Int {
        val index = when {
            abi != null -> requireNotNull(ABI_INDEX[abi]) { "no version index for ABI $abi" }
            bundle -> BUNDLE
            else -> UNIVERSAL
        }
        return base(versionName) * 10 + index
    }
}
