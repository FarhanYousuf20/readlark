// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.segments

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

/**
 * Everything that decides a segment's audio bytes (ARCHITECTURE §8.3, I12). Nothing else may go
 * into the key, and none of these may be left out: a segment can never be wrong, only unused.
 */
data class SegmentKeyInputs(
    val docSha: String,
    /** [SegmentKeys.textHash] of the unit's spoken text. */
    val normalizedTextHash: String,
    val voiceId: String,
    /** The render speed band, in tenths (1.5x = 15). */
    val renderBandTenths: Int,
    /** Model SHA, or for the system voice its engine package, versionCode and voice name (§8.3). */
    val modelFingerprint: String,
    val pipelineVersion: Int,
    val renderVersion: Int,
)

/** Content-addressed segment keys (§8.3): SHA-256 of a length-prefixed encoding, lowercase hex. */
object SegmentKeys {
    fun key(inputs: SegmentKeyInputs): String = with(inputs) {
        sha256(
            canonical(
                docSha,
                normalizedTextHash,
                voiceId,
                renderBandTenths.toString(),
                modelFingerprint,
                pipelineVersion.toString(),
                renderVersion.toString(),
            ),
        )
    }

    fun textHash(spokenText: String): String = sha256(spokenText.toByteArray(Charsets.UTF_8))

    /** Each field as a 4-byte big-endian length then its UTF-8 bytes, so field boundaries are never ambiguous. */
    private fun canonical(vararg fields: String): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fields.forEach {
                val utf8 = it.toByteArray(Charsets.UTF_8)
                out.writeInt(utf8.size)
                out.write(utf8)
            }
        }
        return bytes.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { b ->
            val v = b.toInt() and BYTE
            "${HEX[v shr NIBBLE]}${HEX[v and LOW]}"
        }

    private const val HEX = "0123456789abcdef"
    private const val BYTE = 0xFF
    private const val NIBBLE = 4
    private const val LOW = 0x0F
}
