// SPDX-License-Identifier: Apache-2.0
// Android TextToSpeech to WAV: synthesizeToFile, resampled to 24 kHz mono (ARCHITECTURE §11.1).
plugins {
    alias(libs.plugins.readlark.android.library)
}

dependencies {
    api(project(":tts-api"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android) // the engine starts on the main thread
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
