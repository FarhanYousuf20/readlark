// SPDX-License-Identifier: GPL-3.0-or-later
// P6-01b: generates the app's baseline profile and runs the startup and frame-timing macrobenchmarks
// (TEST_STRATEGY §9) against a release-like build. A test APK only; nothing here ships.
plugins {
    alias(libs.plugins.readlark.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

baselineProfile {
    useConnectedDevices = true // the gate emulator or the owner's phone, pinned by ANDROID_SERIAL
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
