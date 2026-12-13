// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import org.junit.Assert.assertEquals
import org.junit.Test

/** F01 row states: "Reading pages…" until the first 4 pages are in, E-IMP-04 for scans, else ready. */
class ExtractionStatusTest {
    @Test fun readingPagesUntilTheFirstFourAreIn() {
        assertEquals(DocStatus.Reading(0, 312), ExtractionStatus.status(0, 312, running = true, scanOnly = false))
        assertEquals(DocStatus.Reading(3, 312), ExtractionStatus.status(3, 312, running = true, scanOnly = false))
        assertEquals(DocStatus.Ready, ExtractionStatus.status(4, 312, running = true, scanOnly = false))
    }

    @Test fun aShortBookIsReadyWhenAllItsPagesAreIn() {
        assertEquals(DocStatus.Reading(1, 2), ExtractionStatus.status(1, 2, running = true, scanOnly = false))
        assertEquals(DocStatus.Ready, ExtractionStatus.status(2, 2, running = true, scanOnly = false))
    }

    @Test fun aStoppedJobIsNotShownAsReading() {
        assertEquals(DocStatus.Ready, ExtractionStatus.status(1, 312, running = false, scanOnly = false))
    }

    @Test fun scanOnlyWinsOverEverything() {
        assertEquals(DocStatus.ScanOnly, ExtractionStatus.status(20, 50, running = false, scanOnly = true))
        assertEquals(DocStatus.ScanOnly, ExtractionStatus.status(2, 50, running = true, scanOnly = true))
    }
}
