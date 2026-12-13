// SPDX-License-Identifier: GPL-3.0-or-later
plugins {
    `kotlin-dsl`
}

group = "com.publicshare.readlark.buildlogic"

java { toolchain { languageVersion = JavaLanguageVersion.of(17) } }

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)
    compileOnly(libs.ksp.gradle.plugin)
    compileOnly(libs.hilt.gradle.plugin)
    compileOnly(libs.detekt.gradle.plugin)

    testImplementation(libs.junit5.api)
    testRuntimeOnly(libs.junit5.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test { useJUnitPlatform() }

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "readlark.android.application"
            implementationClass = "com.publicshare.readlark.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidTest") {
            id = "readlark.android.test"
            implementationClass = "com.publicshare.readlark.buildlogic.AndroidTestConventionPlugin"
        }
        register("androidLibrary") {
            id = "readlark.android.library"
            implementationClass = "com.publicshare.readlark.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("jvmLibrary") {
            id = "readlark.jvm.library"
            implementationClass = "com.publicshare.readlark.buildlogic.JvmLibraryConventionPlugin"
        }
        register("compose") {
            id = "readlark.compose"
            implementationClass = "com.publicshare.readlark.buildlogic.ComposeConventionPlugin"
        }
        register("hilt") {
            id = "readlark.hilt"
            implementationClass = "com.publicshare.readlark.buildlogic.HiltConventionPlugin"
        }
    }
}
