// SPDX-License-Identifier: GPL-3.0-or-later
// Pure Kotlin/JVM: no Android imports (ARCHITECTURE §3). Output identical under any default locale (I10).
plugins {
    alias(libs.plugins.readlark.jvm.library)
}

detekt {
    config.from(rootProject.file("config/detekt/text.yml"))
}

dependencies {
    // Only the rule classes: detekt runs them on its own Kotlin runtime.
    detektPlugins(project(":detekt-rules")) { isTransitive = false }
}

// Golden snapshots (F06-AT01): `-PupdateGoldens=true` rewrites them; review the diff before keeping it.
tasks.withType<Test>().configureEach {
    val goldens = layout.projectDirectory.dir("src/test/resources/golden")
    systemProperty("readlark.goldenDir", goldens.asFile.absolutePath)
    systemProperty("readlark.updateGoldens", providers.gradleProperty("updateGoldens").getOrElse("false"))
    // PortableRegexTest: no plain Regex( in :text's own code
    val sources = layout.projectDirectory.dir("src/main/kotlin")
    systemProperty("readlark.textSources", sources.asFile.absolutePath)
    inputs.dir(sources).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(goldens).withPathSensitivity(PathSensitivity.RELATIVE)
}

// The golden corpus and its rendering (src/test/corpus): the JVM tests here, and the device test in the app
// (TextOnDeviceTest), which checks the same snapshots on Android's own regular expressions.
sourceSets.named("test") {
    kotlin.srcDir("src/test/corpus/kotlin")
}
