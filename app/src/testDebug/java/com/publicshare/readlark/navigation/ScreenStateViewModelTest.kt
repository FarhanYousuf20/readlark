// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** P2-03: the open sheet lives in the route's SavedStateHandle, and a start sheet opens only once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreenStateViewModelTest {
    @Test fun theOpenSheetIsInTheSavedState() {
        val handle = SavedStateHandle()
        val vm = ScreenStateViewModel(handle)
        vm.open(SheetRoute.SleepTimer)
        // A new ViewModel over the same saved values: what the system rebuilds after process death.
        val restored = ScreenStateViewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
        assertEquals(SheetRoute.SleepTimer, SheetRoute.decode(restored.sheet.value))
        restored.open(null)
        assertEquals(null, SheetRoute.decode(restored.sheet.value))
    }

    @Test fun aStartSheetOpensOnceAndNotAgainAfterARestore() {
        val handle = SavedStateHandle()
        val vm = ScreenStateViewModel(handle)
        vm.seed(SheetRoute.Speed)
        assertEquals(SheetRoute.Speed, SheetRoute.decode(vm.sheet.value))
        vm.open(null) // the user closed it
        val restored = ScreenStateViewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
        restored.seed(SheetRoute.Speed)
        assertEquals(null, SheetRoute.decode(restored.sheet.value))
    }
}
