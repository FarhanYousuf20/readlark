// SPDX-License-Identifier: GPL-3.0-or-later
// End-to-end tests that drive the installed app from outside its process (TEST_STRATEGY §5, P2-02).
plugins {
    alias(libs.plugins.readlark.android.test)
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.core.ktx) // FileProvider, to share files like another app does
    implementation(libs.media3.session) // AT-08: another app's MediaController
    implementation(libs.pdfbox.android) // writes the password PDF for F01-AT06 (test APK only)
}
