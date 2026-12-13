// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract

import android.os.Build
import android.os.ext.SdkExtensions
import com.publicshare.readlark.data.extract.pdfbox.PdfBoxTextSource
import com.publicshare.readlark.text.PdfOpenResult
import com.publicshare.readlark.text.PdfTextSource
import java.net.URI
import javax.inject.Inject

/**
 * The PDF text reader for this phone (owner, 4 Dec 2026): androidx.pdf where the platform can give
 * it page text (Android 12 or later with SDK extension 13; it throws below that), else PdfBox in
 * the isolated `:pdf` process. Pages are drawn by androidx.pdf on every phone.
 */
class DevicePdfTextSource @Inject constructor(
    private val platform: AndroidPdfTextSource,
    private val pdfBox: PdfBoxTextSource,
) : PdfTextSource {
    override suspend fun open(uri: URI): PdfOpenResult = (if (platformText) platform else pdfBox).open(uri)

    companion object {
        /** androidx.pdf 1.0.0-beta01: "Operation supported above S + SDK extension >= 13". */
        private const val MIN_S_EXTENSION = 13

        val platformText: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= MIN_S_EXTENSION
    }
}
