// SPDX-License-Identifier: GPL-3.0-or-later
// SegmentIndex (the only code that deletes segment files), atomic commit, pins, content keys.
plugins {
    alias(libs.plugins.readlark.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room) // P4-01: segindex.db, schema exported to schemas/
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":tts-api"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
