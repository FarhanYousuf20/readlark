// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A4 §1 (A5 T-03): the bundled manifest pins every model; the store sees only whole files. */
class ModelManifestTest {
    @get:Rule val tmp = TemporaryFolder()

    private val shipped = ModelManifest.parse(
        File("src/main/assets/${ModelManifest.ASSET}").readText(),
    )

    @Test fun theShippedManifestPinsEveryModel() {
        assertEquals(listOf(ModelManifest.KOKORO, ModelManifest.PHONON), shipped.map { it.id })
        shipped.forEach {
            assertEquals(64, it.sha256.length)
            assertTrue(it.bytes > 0)
            assertTrue("pinned to a commit: ${it.mirrors}", it.mirrors.all { m -> "/resolve/" in m && "/main/" !in m })
            assertEquals(listOf("arm64-v8a"), it.abis)
        }
    }

    @Test fun unpinnedOrMutableModelsAreRefused() {
        val good = File("src/main/assets/${ModelManifest.ASSET}").readText()
        assertThrows(IllegalArgumentException::class.java) {
            ModelManifest.parse(good.replace(shipped[0].sha256, "not-a-hash"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ModelManifest.parse(good.replace("bf1c2405642aa310bd210205c22d3ae1abc253fb", "main"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            ModelManifest.parse(good.replace("\"schema\": 1", "\"schema\": 2"))
        }
    }

    @Test fun onlyAWholeFileAtTheExactSizeIsInstalled() {
        val store = ModelStore(tmp.root)
        val phonon = shipped.single { it.id == ModelManifest.PHONON }
        assertNull(store.installed(phonon))
        store.fileOf(phonon).apply { parentFile!!.mkdirs() }.writeBytes(ByteArray(10))
        assertNull("a partial file is not a model", store.installed(phonon))
        java.io.RandomAccessFile(store.fileOf(phonon), "rw").use { it.setLength(phonon.bytes) }
        assertNotNull(store.installed(phonon))
    }
}
