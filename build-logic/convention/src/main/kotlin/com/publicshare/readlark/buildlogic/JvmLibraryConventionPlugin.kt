// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Pure Kotlin/JVM modules (:text, :detekt-rules): no Android dependencies at all. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        configureJavaToolchainless()
        configureCommon(vintage = false)
        // CLAUDE.md runs unit tests with `testDebugUnitTest`; without this alias, JVM modules' tests would be skipped.
        tasks.register("testDebugUnitTest") {
            group = "verification"
            description = "Runs this JVM module's unit tests (same name as Android modules' task)."
            dependsOn("test")
        }
        Unit
    }
}
