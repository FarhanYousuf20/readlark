// SPDX-License-Identifier: GPL-3.0-or-later
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Readlark"

// Modules from docs/ARCHITECTURE.md §3. :synth-service arrives in v1.1.
// Every module needs a line in gradle/module-licences.properties (checkLicenceBoundary).
include(":app")
include(":playback")
include(":segments")
include(":text")
include(":tts-api")
include(":tts-system")
include(":tts-mediapipe")
include(":models")
include(":kokoro_pack") // play flavor: Play Asset Delivery packs (P5-03)
include(":phonon_pack")
include(":diagnostics")
include(":testing")
include(":e2e")
include(":baselineprofile") // P6-01b: baseline profile and macrobenchmarks (test APK only)
include(":detekt-rules")
include(":lint-checks")
