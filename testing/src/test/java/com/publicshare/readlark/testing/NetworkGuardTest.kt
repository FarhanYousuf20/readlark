// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.testing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
import java.net.URI

class NetworkGuardTest {
    /** 192.0.2.1 is TEST-NET-1 (RFC 5737): never routed, and no DNS lookup is needed. */
    private val outside = InetSocketAddress("192.0.2.1", 443)

    private fun statement(body: () -> Unit) = object : Statement() {
        override fun evaluate() = body()
    }

    @Test fun failsATestThatOpensASocket() {
        val guard = NetworkGuard()
        val test = guard.apply(statement { Socket().use { it.connect(outside, 1_000) } }, Description.EMPTY)
        val error = assertThrows<AssertionError> { test.evaluate() }
        assertTrue("192.0.2.1" in error.message.orEmpty())
    }

    @Test fun failsEvenWhenTheCodeSwallowsTheError() {
        val guard = NetworkGuard()
        val test = guard.apply(
            statement { runCatching { Socket().use { it.connect(outside, 1_000) } } },
            Description.EMPTY,
        )
        assertThrows<AssertionError> { test.evaluate() }
        assertEquals(listOf("socket://192.0.2.1:443"), guard.violations)
    }

    @Test fun blocksHttp() {
        val guard = NetworkGuard()
        val test = guard.apply(
            statement {
                val connection = URI("http://192.0.2.1/model.bin").toURL().openConnection() as HttpURLConnection
                connection.connectTimeout = 1_000
                connection.connect()
            },
            Description.EMPTY,
        )
        assertThrows<AssertionError> { test.evaluate() }
    }

    @Test fun allowsLoopbackForLocalTestServersAndRestoresTheSelector() {
        val before = ProxySelector.getDefault()
        val guard = NetworkGuard()
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            guard.apply(statement { Socket().use { it.connect(server.localSocketAddress, 1_000) } }, Description.EMPTY)
                .evaluate()
        }
        assertTrue(guard.violations.isEmpty())
        assertSame(before, ProxySelector.getDefault())
    }
}
