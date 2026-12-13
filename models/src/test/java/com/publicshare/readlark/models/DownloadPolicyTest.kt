// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** U26 (F05, A4 §2): the space check, retries, mirrors and the error after the last one. */
class DownloadPolicyTest {
    private val mb = DownloadPolicy.MB

    @Test fun u26SpaceIsTwoPointOneTimesTheSizePlus200Mb() {
        val kokoro = 294_750_530L
        assertEquals(818_976_113L, DownloadPolicy.spaceNeeded(kokoro)) // ceil(2.1 × size) + 200 MB
        assertEquals(819L, DownloadPolicy.neededMb(kokoro))
        assertNull(DownloadPolicy.spaceCheck(DownloadPolicy.spaceNeeded(kokoro), kokoro))
        val oneShort = DownloadPolicy.spaceNeeded(kokoro) - 1
        assertEquals(DownloadError.NoSpace(819), DownloadPolicy.spaceCheck(oneShort, kokoro))
        assertEquals(DownloadError.NoSpace(384), DownloadPolicy.spaceCheck(10 * mb, 87_205_888L)) // Phonon
    }

    private data class Row(val mirror: Int, val attempt: Int, val outcome: Outcome, val expect: Next)

    @Test fun u26RetriesMirrorsAndTheLastError() {
        val rows = listOf(
            // A host failure: three retries on the same mirror, 5 s, 30 s, 2 min apart.
            Row(0, 0, Outcome.FAILED, Next.Retry(0, 1, 5_000)),
            Row(0, 1, Outcome.FAILED, Next.Retry(0, 2, 30_000)),
            Row(0, 2, Outcome.FAILED, Next.Retry(0, 3, 120_000)),
            Row(0, 3, Outcome.FAILED, Next.Retry(1, 0, 0)), // then the next mirror at once
            // A damaged file or a stall: the next mirror at once.
            Row(0, 0, Outcome.DAMAGED, Next.Retry(1, 0, 0)),
            Row(0, 1, Outcome.STALLED, Next.Retry(1, 0, 0)),
            // After the last mirror: E-DL-03 if damaged, E-DL-04 otherwise.
            Row(1, 0, Outcome.DAMAGED, Next.GiveUp(DownloadError.Damaged)),
            Row(1, 0, Outcome.STALLED, Next.GiveUp(DownloadError.AllFailed)),
            Row(1, 3, Outcome.FAILED, Next.GiveUp(DownloadError.AllFailed)),
            Row(1, 1, Outcome.FAILED, Next.Retry(1, 2, 30_000)),
        )
        rows.forEach {
            assertEquals("$it", it.expect, DownloadPolicy.next(it.mirror, it.attempt, it.outcome, mirrors = 2))
        }
    }
}
