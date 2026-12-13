// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.security

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * CLAUDE.md 4, A5 T-13, from Phase 5: the app holds INTERNET only because DownloadManager refuses
 * the voice download without it. Its network policy, read from inside the app's own process, allows
 * no plain HTTP anywhere (debug builds: the local test mirror only). Which code may use the network
 * at all is [com.publicshare.readlark.NetworkSourcesTest]'s check; which hosts it may reach is the
 * policy's certificate allow-list, proven by a real download only from the mirrors.
 */
@RunWith(AndroidJUnit4::class)
class NetworkPolicyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** A6's network permissions: INTERNET for the download, ACCESS_NETWORK_STATE (Media3's); nothing else. */
    @Test fun theNetworkPermissionsAreA6sOnly() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val network = info.requestedPermissions.orEmpty().filter { "NETWORK" in it || "INTERNET" in it || "WIFI" in it }
        assertEquals(setOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE"), network.toSet())
    }

    @Test fun plainHttpIsRefusedEverywhere() {
        val policy = NetworkSecurityPolicy.getInstance()
        assertFalse(policy.isCleartextTrafficPermitted)
        listOf("huggingface.co", "github.com", "example.com", "10.0.2.2").forEach {
            assertFalse(it, policy.isCleartextTrafficPermitted(it))
        }
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val local = policy.isCleartextTrafficPermitted("127.0.0.1")
        assertEquals("the local test mirror, debug builds only", debuggable, local)
    }
}
