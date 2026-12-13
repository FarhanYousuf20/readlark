// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.DetektCreateBaselineTask
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

internal const val COMPILE_SDK = 37
internal const val MIN_SDK = 28    // A1 ADR 11: androidx.pdf floor
internal const val TARGET_SDK = 36 // A1 ADR 11, CLAUDE.md
internal val JAVA_VERSION = JavaVersion.VERSION_17
internal const val NAMESPACE_ROOT = "com.publicshare.readlark"

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** :tts-api -> com.publicshare.readlark.tts.api */
internal fun Project.defaultNamespace(): String =
    NAMESPACE_ROOT + "." + path.removePrefix(":").replace(':', '.').replace('-', '.')

internal fun Project.configureKotlinJvm() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(JAVA_VERSION.toString()))
            allWarningsAsErrors.set(false)
        }
    }
}

/** JUnit 5 for every unit test (TEST_STRATEGY §1). [vintage] adds the JUnit 4 engine for Robolectric/Roborazzi. */
internal fun Project.configureUnitTests(vintage: Boolean) {
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        // Robolectric on SDK 36 (Java 21) reaches into FileDescriptor internals.
        if (vintage) jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
    }
    dependencies {
        add("testImplementation", libs.findLibrary("junit5-api").get())
        add("testImplementation", libs.findLibrary("junit5-params").get())
        add("testRuntimeOnly", libs.findLibrary("junit5-engine").get())
        add("testRuntimeOnly", libs.findLibrary("junit-platform-launcher").get())
        if (vintage) {
            add("testImplementation", libs.findLibrary("junit4").get())
            add("testRuntimeOnly", libs.findLibrary("junit5-vintage").get())
        }
    }
}

/** detekt on every module, from config/detekt/detekt.yml on top of detekt's defaults. */
internal fun Project.configureDetekt() {
    pluginManager.apply("io.gitlab.arturbosch.detekt")
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        // Every source set (debug, testDebug, androidTest...), not only main and test.
        source.setFrom(files("src"))
        parallel = true
    }
    // detekt 1.23.8 embeds Kotlin 2.0 and would otherwise pass the build JVM (e.g. 25) as its target.
    tasks.withType<Detekt>().configureEach { jvmTarget = JAVA_VERSION.toString() }
    tasks.withType<DetektCreateBaselineTask>().configureEach { jvmTarget = JAVA_VERSION.toString() }
}

internal fun Project.configureJavaToolchainless() {
    extensions.findByType(JavaPluginExtension::class.java)?.apply {
        sourceCompatibility = JAVA_VERSION
        targetCompatibility = JAVA_VERSION
    }
}

/** Readlark's lint rules (:lint-checks, Apache-2.0) in every Android module: only the rule jar, on lint's own Kotlin. */
internal fun Project.configureLintChecks() {
    dependencies {
        add("lintChecks", project(mapOf("path" to ":lint-checks"))).also {
            (it as? org.gradle.api.artifacts.ModuleDependency)?.isTransitive = false
        }
    }
}

/** Everything every module gets. */
internal fun Project.configureCommon(vintage: Boolean) {
    configureKotlinJvm()
    configureUnitTests(vintage)
    configureDetekt()
    registerLicenceBoundaryCheck()
}
