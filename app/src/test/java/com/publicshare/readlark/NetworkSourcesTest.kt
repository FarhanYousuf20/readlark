// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * CLAUDE.md 4, NFR-SEC-01, A5 T-13: no shipped code reaches the network except the voice download,
 * which hands one URL to the system's DownloadManager (`foss`) or one pack name to Play (`play`). A
 * scan of every module's shipped source sets, flavors included: a new network call anywhere else
 * fails here before review. Test code is exempt (the device tests' local mirror).
 */
class NetworkSourcesTest {
    private val root = File(System.getProperty("readlark.repoRoot") ?: error("readlark.repoRoot is not set"))

    private val network = listOf(
        "java.net.URL", "URL(", ".toURL()", "HttpURLConnection", "HttpsURLConnection", "java.net.Socket",
        "Socket(", "DatagramSocket", "okhttp3", "io.ktor", "retrofit2", "WebView", "DownloadManager.Request",
        "HttpDataSource", "Cronet", "android.net.http",
    )

    /** Test apps, build tooling and the device spike: never in the APK. */
    private val notShipped = setOf("e2e", "testing", "spike", "lint-checks", "detekt-rules")

    /**
     * The one place, by path from the repo root; and `NoUrlConnections` (P5-06), which names these
     * classes only to refuse every web request in the app's processes (`NoUrlConnectionsTest`).
     */
    private val allowed = setOf(
        "models/src/main/java/com/publicshare/readlark/models/DownloadManagerTransfer.kt",
        "app/src/main/java/com/publicshare/readlark/NoUrlConnections.kt",
    )

    private fun usesNetwork(line: String) = !line.trimStart().startsWith("//") && network.any(line::contains)

    @Test fun onlyTheVoiceDownloadUsesTheNetwork() {
        val hits = root.listFiles().orEmpty().filter { File(it, "build.gradle.kts").isFile && it.name !in notShipped }
            .flatMap { module -> listOf("main", "debug", "release", "foss", "play").map { File(module, "src/$it") } }
            .flatMap { dir -> dir.walkTopDown().filter { it.extension == "kt" || it.extension == "java" } }
            .filter { file -> file.readLines().any(::usesNetwork) }
            .map { it.relativeTo(root).path }
            .toSortedSet()
        assertEquals(allowed, hits)
    }
}
