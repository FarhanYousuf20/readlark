// SPDX-License-Identifier: GPL-3.0-or-later
// Custom detekt rules. Loaded by :text only (see text/build.gradle.kts).
plugins {
    alias(libs.plugins.readlark.jvm.library)
}

dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
}
