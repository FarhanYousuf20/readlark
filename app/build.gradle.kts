// SPDX-License-Identifier: GPL-3.0-or-later
import com.android.build.api.variant.FilterConfiguration
import com.publicshare.readlark.buildlogic.VersionScheme
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.readlark.android.application)
    alias(libs.plugins.readlark.compose)
    alias(libs.plugins.readlark.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.kotlin.serialization) // type-safe routes (P2-01)
    alias(libs.plugins.room) // P4-01: library.db and extract.db, schemas exported to schemas/
    alias(libs.plugins.aboutlibraries.android) // F10 ST5: every runtime dependency's licence, at build time
    alias(libs.plugins.androidx.baselineprofile) // P6-01b: the profile :baselineprofile generates ships in release
}

// F10 Licences (P4-14b): generated from each runtime dependency's Maven metadata during the build,
// plus the hand-kept entries in config/aboutlibraries/ (models, fonts, icons). Offline: the build
// makes no request for licence texts or funding.
aboutLibraries {
    offlineMode = true
    collect {
        configPath = file("config/aboutlibraries")
    }
    license {
        // A licence not listed here fails the build (F10-AT04); adding one is a decision, not a default.
        strictMode = com.mikepenz.aboutlibraries.plugin.StrictMode.FAIL
        allowedLicenses.addAll(
            "Apache-2.0",
            "BSD-3-Clause",
            "OFL-1.1",
            "Bouncy Castle Licence", // MIT-style; PdfBox-Android's crypto (no SPDX id in its metadata)
            // The play flavor's Play Asset Delivery and its Play services parts (owner, 7 Dec 2026), under
            // the GPL section 7 permission in LICENSE-EXCEPTION.md; checkFossHasNoPlay keeps them out of foss.
            "PCSDKToS",
            "ASDKL",
        )
    }
    library {
        requireLicense = true // a dependency with no licence information fails the build too
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// No telemetry in any build (CLAUDE.md 3 and 4, A6): MediaPipe would bring Google's usage logging,
// which adds the INTERNET permission and an upload service. Excluded everywhere, so nothing re-adds it.
configurations.configureEach {
    exclude(group = "com.google.android.datatransport")
    exclude(group = "com.google.firebase")
}


/**
 * P5-06 (owner, 7 Dec 2026): the GitHub account behind every outbound link, from `gradle.properties`.
 * Only a GitHub account name is accepted. Empty until P0-08: the links are then placeholders, and
 * asking for a release artifact fails (`checkReleaseLinks`), so none can ship with them.
 */
val githubOwner: String = providers.gradleProperty("readlark.githubOwner").orElse("").get().trim().also { owner ->
    require(owner.isEmpty() || Regex("[A-Za-z0-9](?:[A-Za-z0-9]|-(?=[A-Za-z0-9])){0,38}").matches(owner)) {
        "readlark.githubOwner must be a GitHub account name"
    }
}

/** P6-05: true when this Gradle run builds an app bundle (Play), which cannot come with APK splits. */
val askedForBundle = gradle.startParameter.taskNames.any { it.substringAfterLast(':').startsWith("bundle") }

/** P6-05: the release version; every versionCode comes from it ([VersionScheme], U34). */
val appVersionName: String = providers.gradleProperty("readlark.versionName").get().trim()

android {
    // ARCHITECTURE §14, §15: `foss` (GitHub) downloads models with DownloadManager; `play`
    // gets them from Play Asset Delivery packs. Same application id: a listener can switch channels.
    flavorDimensions += "store"
    productFlavors {
        create("foss") { dimension = "store" }
        create("play") { dimension = "store" }
    }
    assetPacks += listOf(":kokoro_pack", ":phonon_pack") // only bundles carry them; `foss` ships APKs
    defaultConfig {
        // Final (owner, 13 Dec 2026, P0-08): it can never change once on Play.
        applicationId = "com.appsforlife.readlark"
        versionName = appVersionName
        versionCode = VersionScheme.code(appVersionName, abi = null) // per output below (P6-05)
        // P5-06: the one GitHub owner every outbound link comes from (Links.kt); empty until P0-08.
        buildConfigField("String", "GITHUB_OWNER", "\"$githubOwner\"")
    }
    buildFeatures {
        aidl = true // P4-03b: the isolated :pdf process's interface
        buildConfig = true // GITHUB_OWNER (P5-06)
    }
    packaging {
        resources {
            // BouncyCastle (via PdfBox, for encrypted PDFs) ships post-quantum tables, about 8 MB.
            // PDF encryption uses only RC4, AES and RSA, so they are never read (NFR-SIZE-01).
            excludes += "org/bouncycastle/pqc/**"
        }
        jniLibs {
            // MediaPipe runs natural voices on arm64-v8a only (ARCHITECTURE §11.2); its 32-bit and
            // x86 builds (about 100 MB) are never loaded, so they are not shipped (NFR-SIZE-01).
            listOf("armeabi-v7a", "x86", "x86_64").forEach { excludes += "lib/$it/libmediapipe_*.so" }
            // MediaPipe's graph-task library: TTS loads only libmediapipe_tasks_audio_jni, which needs
            // nothing else (15.7 MB installed). Kept in step with :tts-mediapipe, whose tests prove it.
            excludes += "lib/*/libmediapipe_tasks_jni.so"
        }
    }
    // P6-05, ARCHITECTURE §11.6 and §15: GitHub Releases ship one APK per ABI, plus a universal APK.
    // Play gets the bundle, which splits per ABI itself; AGP refuses a bundle while APK splits are on
    // (issuetracker 402800800), so a build asked for a bundle turns them off. Bundles and APKs are
    // therefore built in separate Gradle runs (scripts/build-release.sh).
    splits {
        abi {
            isEnable = !askedForBundle
            reset()
            include(*VersionScheme.ABI_INDEX.keys.toTypedArray())
            isUniversalApk = true
        }
    }
    // P6-05: reproducible builds (anyone can rebuild a GitHub release from its tag and get the same bytes). No block of
    // dependency data encrypted for Google in the APK, and no record of the git commit, which depends on
    // the checkout.
    dependenciesInfo {
        includeInApk = false
    }
    // The text pipeline on Android's own regular expressions (TextOnDeviceTest): the golden corpus and
    // its rendering from :text, and the snapshots it must match, as assets under golden/.
    sourceSets.getByName("androidTest") {
        kotlin.directories += "../text/src/test/corpus/kotlin"
        assets.directories += "../text/src/test/resources"
    }
    testOptions {
        // Robolectric reads the merged resources (fonts, colours) in TokenSwatchPixelTest.
        unitTests.isIncludeAndroidResources = true
    }
    buildTypes {
        release {
            vcsInfo.include = false // P6-05: the same bytes from any checkout of the same source
            // R8 over all code, not only androidx and kotlin (P6-01a); app/proguard-rules.pro adds what
            // the libraries' own rules leave out (MediaPipe's JNI, two optional classes).
            optimization {
                enable = true
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

// The baseline profile is captured on the nonMinified build the profile plugin makes from release: it
// must keep the real class names, or R8 cannot match the profile's rules to the release code (audit
// BS-01). The plugin copies release's R8 setting into it, so it is turned off once the DSL is final.
androidComponents {
    finalizeDsl { dsl ->
        dsl.buildTypes.filter { it.name.startsWith("nonMinified") }.forEach { it.optimization.enable = false }
    }
    // P6-05, U34: each APK's code is base x 10 + its ABI's index; the universal APK 0. The play flavor's
    // main output is its bundle's code: 9, above every APK (owner, 12 Dec 2026).
    onVariants { variant ->
        val play = variant.flavorName == "play"
        variant.outputs.forEach { output ->
            val abi = output.filters.firstOrNull { it.filterType == FilterConfiguration.FilterType.ABI }?.identifier
            output.versionCode.set(VersionScheme.code(appVersionName, abi, bundle = play && abi == null))
        }
    }
}

// P6-01b: one baseline profile for both flavors (their code differs only in the download channel),
// generated from the foss build into src/main.
baselineProfile {
    mergeIntoMain = true
}

dependencies {
    implementation(libs.androidx.profileinstaller) // installs the baseline profile on first launch (P6-01b)
    baselineProfile(project(":baselineprofile"))
    implementation(project(":playback"))
    implementation(project(":text"))
    implementation(project(":models"))
    implementation(project(":diagnostics"))
    implementation(project(":tts-system")) // the phone voice; the app wires engines into :tts-api's registry (P4-07)
    implementation(project(":tts-mediapipe")) // Kokoro and Phonon (P5-01)
    implementation(project(":segments")) // the measured rates (EngineCapability): benchmark and default voice (P5-04)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)
    // Declared so the app ships the pinned coroutines, not the older one Compose and Room bring (P4-01).
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.pdf.document.service)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.pdfbox.android) // Apache-2.0; runs only in the isolated :pdf process
    implementation(libs.androidx.hilt.viewmodel.compose)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json) // real org.json on the JVM (android.jar has only stubs)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.roborazzi.accessibility.check)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(project(":segments")) // I9 test opens segindex.db
    androidTestImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(project(":segments")) // A6 deletion tests build a segment index
    testImplementation(project(":testing"))
    androidTestImplementation(project(":testing"))
    androidTestImplementation(libs.androidx.espresso.core)
    "playImplementation"(libs.play.asset.delivery) // never in `foss` (checkFossHasNoPlay)
}

// ThemeTokensTest and TokenSwatchPixelTest compare the theme with the design's source of truth.
val tokensJson = rootProject.layout.projectDirectory.file("design/tokens/tokens.json")
val designFonts = rootProject.layout.projectDirectory.dir("design/fonts")
tasks.withType<Test>().configureEach {
    inputs.file(tokensJson).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(designFonts).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("readlark.tokensJson", tokensJson.asFile.absolutePath)
    systemProperty("readlark.designFonts", designFonts.asFile.absolutePath)
    systemProperty("readlark.repoRoot", rootProject.projectDir.absolutePath)
    inputs.file(rootProject.file("design/DESIGN_SYSTEM.md")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("third_party/material-symbols")).withPathSensitivity(PathSensitivity.RELATIVE)
    // Stage 1 design compare (P1-09): which screen, its design images, where the side-by-side goes.
    val compareCode = providers.gradleProperty("readlark.compareCode").orElse("dev-tokens")
    inputs.property("readlark.compareCode", compareCode)
    systemProperty("readlark.compareCode", compareCode.get())
    systemProperty("readlark.compareOut", layout.buildDirectory.dir("design-compare").get().asFile.absolutePath)
    inputs.dir(rootProject.file("design/screens")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("scripts/design-compare/refs")).withPathSensitivity(PathSensitivity.RELATIVE)
}

// Component and screen goldens (TEST_STRATEGY §4 stage 2), kept in the repo beside the tests.
roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/testDebug/screenshots"))
}

// Device tests only: :testing brings JUnit 5, whose jars each carry the same licence notice.
androidComponents {
    onVariants { variant ->
        variant.androidTest?.packaging?.resources?.excludes?.addAll(
            listOf("META-INF/LICENSE.md", "META-INF/LICENSE-notice.md"),
        )
    }
}

// The documented commands (CLAUDE.md, scripts, settings) predate the flavors (P5-03). They keep
// working on `foss`, the development flavor; the `play` flavor's own tests run by their full names.
mapOf(
    "installDebug" to "installFossDebug",
    "testDebugUnitTest" to "testFossDebugUnitTest",
    "verifyRoborazziDebug" to "verifyRoborazziFossDebug",
    "recordRoborazziDebug" to "recordRoborazziFossDebug",
    "connectedDebugAndroidTest" to "connectedFossDebugAndroidTest",
    "assembleDebugAndroidTest" to "assembleFossDebugAndroidTest",
    "compileReleaseJavaWithJavac" to "compileFossReleaseJavaWithJavac",
).forEach { (alias, target) ->
    if (alias !in tasks.names) {
        tasks.register(alias) {
            group = "readlark"
            description = "Runs $target (the foss flavor)"
            dependsOn(target)
        }
    }
}

// TEST_STRATEGY §6 and LICENSE-EXCEPTION.md: no Google Play or Play services class may reach the foss
// APK. Class names are strings in a dex file, so a byte search over every classes*.dex finds any
// reference, used or not.
val checkFossHasNoPlay = tasks.register("checkFossHasNoPlay") {
    group = "verification"
    description = "Fails if the foss APK holds any Google Play or Play services class"
    dependsOn("assembleFossRelease")
    val apks = layout.buildDirectory.dir("outputs/apk/foss/release")
    // R8 renames classes, so the dex may hold a Play class under a short name: its map keeps the real
    // name (audit BS-06).
    val mapping = layout.buildDirectory.file("outputs/mapping/fossRelease/mapping.txt")
    inputs.dir(apks)
    doLast {
        mapping.get().asFile.takeIf { it.isFile }?.useLines { lines ->
            lines.firstOrNull { it.startsWith("com.google.android.play.") || it.startsWith("com.google.android.gms.") }
                ?.let { throw GradleException("the foss release maps a Play class: ${it.substringBefore(" ->")}") }
        }
        val needles = listOf("Lcom/google/android/play/", "Lcom/google/android/gms/").map(String::toByteArray)
        val files = apks.get().asFile.listFiles().orEmpty().filter { it.extension == "apk" }
        check(files.isNotEmpty()) { "no foss release APK to scan" }
        files.forEach { apk ->
            ZipFile(apk).use { zip ->
                zip.entries().asSequence().filter { it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { dex ->
                    val bytes = zip.getInputStream(dex).readBytes()
                    needles.forEach { needle ->
                        val found = (0..bytes.size - needle.size).any { i -> needle.indices.all { bytes[i + it] == needle[it] } }
                        if (found) throw GradleException("${apk.name}/${dex.name} references ${String(needle)}")
                    }
                }
            }
        }
    }
}
tasks.named("check") { dependsOn(checkFossHasNoPlay) }

// P5-06: a release artifact is never made with placeholder links. `checkReleaseLinks` is the release
// workflow's own step (P6); asking for any release assemble or bundle task by name runs the same check.
val releaseLinksMissing = githubOwner.isEmpty()
val checkReleaseLinks by tasks.registering {
    group = "verification"
    description = "Fails while the outbound links are placeholders (readlark.githubOwner unset, P0-08)."
    val missing = releaseLinksMissing
    doLast {
        check(!missing) { "Set readlark.githubOwner in gradle.properties (P0-08) before a release: the links are placeholders" }
    }
}
val askedForRelease = gradle.startParameter.taskNames.any { Regex("(assemble|bundle)\\w*Release$").containsMatchIn(it) }
if (askedForRelease) {
    tasks.matching { Regex("^(assemble|bundle)\\w*Release$").matches(it.name) }.configureEach { dependsOn(checkReleaseLinks) }
}
