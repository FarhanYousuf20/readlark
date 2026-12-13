// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import com.publicshare.readlark.testing.NetworkGuard
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * AT-06 (P5-06): a web request from inside Readlark, the shape MediaPipe's usage-stats uploader
 * uses, fails like a phone with no network and never reaches a socket. Other URL kinds are untouched.
 */
class NoUrlConnectionsTest {
    @get:Rule val network = NetworkGuard()

    private val factory = NoUrlConnections()

    private fun open(spec: String): HttpURLConnection {
        val protocol = spec.substringBefore(':')
        return URL(null, spec, factory.createURLStreamHandler(protocol)).openConnection() as HttpURLConnection
    }

    @Test fun aWebRequestFailsBeforeAnySocket() {
        for (spec in listOf("https://play.googleapis.com/log", "http://example.com/", "HTTPS://example.com/")) {
            val connection = open(spec)
            connection.requestMethod = "POST"
            connection.doOutput = true
            assertThrows(IOException::class.java) { connection.connect() }
            assertThrows(IOException::class.java) { connection.outputStream }
            assertThrows(IOException::class.java) { connection.inputStream }
            assertThrows(IOException::class.java) { connection.responseCode }
            connection.disconnect()
        }
    }

    /** Installed (or already, by the app under Robolectric), every web URL in the VM is refused. */
    @Test fun installedItRefusesEveryWebUrlAndASecondInstallIsHarmless() {
        NoUrlConnections.install()
        NoUrlConnections.install()
        assertTrue(NoUrlConnections.isInstalled())
        assertThrows(IOException::class.java) {
            (URL("https://play.googleapis.com/log").openConnection() as HttpURLConnection).responseCode
        }
    }

    @Test fun otherKindsOfUrlAreLeftToTheSystem() {
        for (protocol in listOf("file", "jar", "content")) assertNull(factory.createURLStreamHandler(protocol))
    }
}
