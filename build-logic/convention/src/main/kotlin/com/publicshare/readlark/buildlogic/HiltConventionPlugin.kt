// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Hilt with KSP (A1 ADR 04). */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")
        dependencies {
            add("implementation", libs.findLibrary("hilt-android").get())
            add("ksp", libs.findLibrary("hilt-compiler").get())
            // Hilt 2.60.1 bundles a Kotlin metadata reader that stops at 2.4; Kotlin 2.5.0 writes 2.5.
            // A newer reader on the processor path is Dagger's documented fix. Remove when Hilt catches up.
            add("ksp", libs.findLibrary("kotlin-metadata-jvm").get())
        }
    }
}
