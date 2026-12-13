// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.elementNames
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalSerializationApi::class)
class RoutesTest {
    /** The serial names of every subclass, from the sealed serializer: a new route cannot be missed. */
    private fun subclasses(descriptor: kotlinx.serialization.descriptors.SerialDescriptor) =
        descriptor.getElementDescriptor(1).elementNames.toSet()

    @Test fun everyScreenRouteHasASample() {
        val listed = AppRoutes.screens.map { it::class.qualifiedName }.toSet()
        assertEquals(subclasses(Route.serializer().descriptor), listed)
        assertEquals(11, listed.size) // P2-01's ten screens, plus VO2/VO3 for one voice (P5-05)
    }

    @Test fun everySheetHasASampleAndAScreenToOpenOn() {
        val listed = AppRoutes.sheets.map { it::class.qualifiedName }.toSet()
        assertEquals(subclasses(SheetRoute.serializer().descriptor), listed)
        AppRoutes.sheets.forEach { assertTrue(it.host in AppRoutes.screens, "$it") }
    }

    @Test fun sheetsSurviveSavedState() {
        (AppRoutes.sheets + SheetRoute.BookActions("ab:cd")).forEach {
            assertEquals(it, SheetRoute.decode(SheetRoute.encode(it)))
        }
        assertEquals("", SheetRoute.encode(null))
        assertNull(SheetRoute.decode(""))
        assertNull(SheetRoute.decode("book-actions")) // a missing document key is no sheet
        assertNull(SheetRoute.decode("unknown"))
    }
}
