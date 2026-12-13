// SPDX-License-Identifier: GPL-3.0-or-later
// Shared fakes for tests (TEST_STRATEGY §1, P1-07): FakeSynthesizer, FakeClock, FakeSegmentStore,
// FakePdfSource, sample books, NetworkGuard. Used only from test source sets. The Apache-2.0
// :tts-* modules cannot use it (the licence check covers test dependencies too).
plugins {
    alias(libs.plugins.readlark.android.library)
}

dependencies {
    api(project(":tts-api"))
    api(project(":segments"))
    api(project(":text"))
    api(libs.kotlinx.coroutines.core)
    implementation(libs.junit4) // NetworkGuard as a JUnit 4 rule (Robolectric, instrumented tests)
    implementation(libs.junit5.api) // and as a JUnit 5 extension
    testImplementation(libs.kotlinx.coroutines.test)
}
