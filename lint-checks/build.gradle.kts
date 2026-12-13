// SPDX-License-Identifier: Apache-2.0
// Readlark's Android Lint rules, loaded into every Android module by the convention plugins.
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.readlark.jvm.library)
}

// Lint 32.5.3 runs on Kotlin 2.2: compile the rules for that runtime.
kotlin {
    compilerOptions {
        apiVersion.set(KotlinVersion.KOTLIN_2_2)
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
    }
}

dependencies {
    compileOnly(libs.lint.api)
    compileOnly(libs.lint.checks)

    testImplementation(libs.lint.api)
    testImplementation(libs.lint.checks)
    testImplementation(libs.lint.tests)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit5.vintage) // lint's test harness is JUnit 4
}

// Lint's test harness needs the Android SDK (android.jar) to resolve android.graphics.Color.
val sdkDir: String? = System.getenv("ANDROID_HOME")
    ?: rootProject.file("local.properties").takeIf { it.exists() }
        ?.readLines()?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter("=")
tasks.withType<Test>().configureEach {
    if (sdkDir != null) environment("ANDROID_HOME", sdkDir)
}
