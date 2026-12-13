// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import com.publicshare.readlark.text.PdfTextSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface ExtractModule {
    @Binds
    fun pdfTextSource(source: DevicePdfTextSource): PdfTextSource
}
