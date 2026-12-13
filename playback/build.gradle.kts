// SPDX-License-Identifier: GPL-3.0-or-later
// PlaybackService, Scheduler, AwaitingSegmentDataSource, ExoPlayer setup, SessionPlayer, sleep timer.
plugins {
    alias(libs.plugins.readlark.android.library)
    alias(libs.plugins.readlark.hilt) // P4-05: provides the segment index and document audio to :app
}

dependencies {
    implementation(project(":segments"))
    api(project(":tts-api"))
    implementation(project(":text"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    api(libs.media3.exoplayer)
    api(libs.media3.session)
    testImplementation(project(":testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit4)
    androidTestImplementation(project(":testing"))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// Device tests only: :testing brings JUnit 5, whose jars each carry the same licence notice.
androidComponents {
    onVariants { variant ->
        variant.androidTest?.packaging?.resources?.excludes?.addAll(
            listOf("META-INF/LICENSE.md", "META-INF/LICENSE-notice.md"),
        )
    }
}
