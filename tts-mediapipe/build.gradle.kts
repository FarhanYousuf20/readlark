// SPDX-License-Identifier: Apache-2.0
// Kokoro and Phonon through MediaPipe TTS (ARCHITECTURE §11.1). arm64-v8a only: never class-loaded
// unless the process is 64-bit (§11.2).
plugins {
    alias(libs.plugins.readlark.android.library)
}

android {
    // The app ships only what TTS loads (app/build.gradle.kts); this test APK does the same, so the
    // device tests prove a sentence renders without MediaPipe's graph-task library.
    packaging { jniLibs { excludes += "lib/*/libmediapipe_tasks_jni.so" } }
}

dependencies {
    api(project(":tts-api"))
    implementation(libs.mediapipe.tasks.audio) {
        // MediaPipe's usage logging (Clearcut through datatransport) is telemetry: not in this app
        // (CLAUDE.md 3 and 4, A6). TTS never calls it; only MediaPipe's graph tasks do.
        exclude(group = "com.google.android.datatransport")
        exclude(group = "com.google.firebase")
        // Guava's nullness annotations, read only by checkers at compile time (and outside the app's
        // licence list: MIT, GPL-2.0 with the classpath exception).
        exclude(group = "org.checkerframework")
    }
    implementation(libs.kotlinx.coroutines.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
