// SPDX-License-Identifier: GPL-3.0-or-later
// The bundled model manifest (A4 §1), the installed models' store (A3) and the download (§14, A4 §2).
plugins {
    alias(libs.plugins.readlark.android.library)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core) // the download driver polls in a coroutine
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit4)
    testImplementation(libs.org.json) // Android's org.json is a stub on the JVM
}
