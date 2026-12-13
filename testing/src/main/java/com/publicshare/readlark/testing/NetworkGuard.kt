// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Fails any test that opens a connection to a host not in [allowedHosts] (TEST_STRATEGY §6; turns
 * NFR-SEC-01 and NFR-PRV-01 into a check). The default allows loopback only, for the local test
 * servers; `:models` tests add the pinned model hosts. The connection is refused and the test fails,
 * even if the code under test catches the error.
 *
 * It works through the default [ProxySelector], which every TCP socket, `HttpURLConnection` and
 * OkHttp consult before connecting. It does not see UDP or bare DNS lookups; the emulator attack
 * test (A5 AT-06) watches those.
 *
 * JUnit 4: `@get:Rule val network = NetworkGuard()`. JUnit 5: `@RegisterExtension val network = NetworkGuard()`.
 */
class NetworkGuard(
    private val allowedHosts: Set<String> = LOOPBACK,
) : TestRule, BeforeEachCallback, AfterEachCallback {
    private val blocked = CopyOnWriteArrayList<String>()
    private var previous: ProxySelector? = null

    /** The connections refused so far, as `scheme://host:port`. */
    val violations: List<String> get() = blocked.toList()

    fun install() {
        blocked.clear()
        previous = ProxySelector.getDefault()
        ProxySelector.setDefault(Guard())
    }

    /** Restores the previous selector, then fails if anything was blocked. */
    fun uninstallAndVerify() {
        ProxySelector.setDefault(previous)
        if (blocked.isNotEmpty()) throw AssertionError("NetworkGuard: the test opened a connection to $blocked")
    }

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            install()
            val failure = runCatching { base.evaluate() }.exceptionOrNull()
            try {
                uninstallAndVerify()
            } catch (guard: AssertionError) {
                failure?.let(guard::addSuppressed)
                throw guard
            }
            failure?.let { throw it }
        }
    }

    override fun beforeEach(context: ExtensionContext) = install()

    override fun afterEach(context: ExtensionContext) = uninstallAndVerify()

    private inner class Guard : ProxySelector() {
        override fun select(uri: URI): List<Proxy> {
            val host = uri.host?.trim('[', ']')?.lowercase()
            if (host != null && host in allowedHosts) return listOf(Proxy.NO_PROXY)
            val target = "${uri.scheme}://$host:${uri.port}"
            blocked += target
            throw SecurityException("NetworkGuard blocked $target")
        }

        override fun connectFailed(uri: URI, address: SocketAddress, error: IOException) = Unit
    }

    companion object {
        val LOOPBACK = setOf("localhost", "127.0.0.1", "::1", "0:0:0:0:0:0:0:1")
    }
}
