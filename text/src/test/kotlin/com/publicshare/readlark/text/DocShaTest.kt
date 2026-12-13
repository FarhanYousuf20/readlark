// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

/** §4.1: a paste's docSha is the SHA-256 of its NFKC UTF-8 bytes. */
class DocShaTest {
    @Test fun knownValue() =
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", DocSha.ofPaste("hello"))

    @Test fun nfkcEquivalentTextIsTheSameDocument() = assertEquals(DocSha.ofPaste("ﬁne"), DocSha.ofPaste("fine"))

    @Test fun differentTextDiffers() = assertNotEquals(DocSha.ofPaste("fine"), DocSha.ofPaste("fine."))
}
