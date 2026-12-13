// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.data.extract.pdfbox;

// The isolated :pdf process's interface (P4-03b, A5 T-01). The file arrives as a read-only
// descriptor: the isolated process can open nothing by itself.
interface IPdfTextService {
    // Opens a PDF. Returns a handle above 0, or -1 if it needs a password, -2 if it cannot be read.
    int open(in ParcelFileDescriptor pdf);

    int pageCount(int handle);

    // The document's metadata Title, or null.
    String title(int handle);

    // One page; keys in PdfBoxPage. Never throws for a bad page: the status says FAILED.
    Bundle page(int handle, int index);

    void close(int handle);
}
