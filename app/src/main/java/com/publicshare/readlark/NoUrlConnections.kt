// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.net.URLStreamHandlerFactory

/**
 * CLAUDE.md 4, A5 T-13 and AT-06 (P5-06): no `http` or `https` request leaves Readlark's own
 * processes. Readlark itself never opens one: the voice download is made by the system's
 * DownloadManager in its own process. But MediaPipe's native TTS library carries a usage-stats
 * uploader that posts to Google through `java.net.HttpURLConnection` (found by AT-06, 7 Dec 2026),
 * and has no switch to turn it off. Installed first in [ReadlarkApp.onCreate], this factory hands
 * every such request a connection that fails before any lookup or socket, as with no network,
 * which the uploader already handles. The network security config's empty trust anchors stay as
 * the second wall.
 */
class NoUrlConnections : URLStreamHandlerFactory {
    override fun createURLStreamHandler(protocol: String): URLStreamHandler? =
        if (protocol.lowercase(java.util.Locale.ROOT) in WEB) Refuse else null

    private object Refuse : URLStreamHandler() {
        override fun openConnection(url: URL): URLConnection = Refused(url)
        override fun openConnection(url: URL, proxy: Proxy?): URLConnection = Refused(url)
    }

    /** Behaves like a connection on a phone with no network: every use that would talk fails. */
    private class Refused(url: URL) : HttpURLConnection(url) {
        override fun connect(): Unit = throw noNetwork()
        override fun getInputStream(): InputStream = throw noNetwork()
        override fun getOutputStream(): OutputStream = throw noNetwork()
        override fun getResponseCode(): Int = throw noNetwork()
        override fun disconnect() = Unit
        override fun usingProxy() = false
        private fun noNetwork(): IOException = ConnectException("Readlark makes no network requests")
    }

    companion object {
        private val WEB = setOf("http", "https")

        /**
         * Once per process. Java allows one factory per VM, and a second call is harmless only if
         * the factory there is this one: Robolectric makes the app again in each test's class
         * loader, so it is checked by name. Any other factory already set is an error.
         */
        // URL throws a bare java.lang.Error when a factory is set; the check replaces it and fails if it is not ours.
        @Suppress("SwallowedException", "TooGenericExceptionCaught")
        fun install() {
            synchronized(URL::class.java) {
                try {
                    URL.setURLStreamHandlerFactory(NoUrlConnections())
                } catch (taken: Error) {
                    check(isInstalled()) { "Another URLStreamHandlerFactory is set: ${taken.message}" }
                }
            }
        }

        /** Whether a web URL opens one of this class's refusing connections, without any request. */
        fun isInstalled(): Boolean =
            URL("https://readlark.invalid/").openConnection().javaClass.name == Refused::class.java.name
    }
}
