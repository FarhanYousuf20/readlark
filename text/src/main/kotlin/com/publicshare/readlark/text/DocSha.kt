// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import java.security.MessageDigest
import java.text.Normalizer

/** Document ids (A3 `docSha`): lowercase hex SHA-256. */
object DocSha {
    /** Pasted text (§4.1): the SHA-256 of its NFKC UTF-8 bytes, so the same text is the same document. */
    fun ofPaste(text: String): String =
        hex(Normalizer.normalize(text, Normalizer.Form.NFKC).toByteArray(Charsets.UTF_8))

    fun hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
}

private const val HEX = "0123456789abcdef"
private const val NIBBLE = 4
private const val LOW = 0x0F

/** Lowercase hex with no locale API (I10). */
fun ByteArray.toHex(): String = buildString(size * 2) {
    this@toHex.forEach { b ->
        append(HEX[(b.toInt() shr NIBBLE) and LOW])
        append(HEX[b.toInt() and LOW])
    }
}
