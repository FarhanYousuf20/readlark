// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.dev

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Release: no overrides. The debug build binds the demo menu's instead (P1-08). */
@Module
@InstallIn(SingletonComponent::class)
object ReleaseDevOverridesModule {
    @Provides
    fun devOverrides(): DevOverrides = DevOverrides.None
}
