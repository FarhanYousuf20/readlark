// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import com.android.build.api.dsl.TestExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * A self-instrumenting test APK (:e2e): it runs in its own process, so it can share files into the
 * app, force-stop it and relaunch it, which a test inside the app's process cannot (P2-02).
 */
class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("com.android.test")
        extensions.configure<TestExtension> {
            namespace = defaultNamespace()
            compileSdk = COMPILE_SDK
            defaultConfig {
                minSdk = MIN_SDK
                targetSdk = TARGET_SDK
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                // :app has two flavors since P5-03; the e2e flows drive the foss build, like the
                // documented commands (`installDebug` and the others are aliases to foss).
                missingDimensionStrategy("store", "foss")
            }
            compileOptions {
                sourceCompatibility = JAVA_VERSION
                targetCompatibility = JAVA_VERSION
            }
            targetProjectPath = ":app"
            experimentalProperties["android.experimental.self-instrumenting"] = true
        }
        configureKotlinJvm()
        configureDetekt()
        registerLicenceBoundaryCheck()
        configureLintChecks()
    }
}
