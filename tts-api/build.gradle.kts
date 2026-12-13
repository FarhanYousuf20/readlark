// SPDX-License-Identifier: Apache-2.0
// Synthesizer, EngineRegistry, capability tiers, WavWriter, Resampler (ARCHITECTURE §3).
// Apache-2.0: may depend only on Apache-2.0 modules (gradle/module-licences.properties).
plugins {
    alias(libs.plugins.readlark.android.library)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core) // the Synthesizer API is suspending
}
