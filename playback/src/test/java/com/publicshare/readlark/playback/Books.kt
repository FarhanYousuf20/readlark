// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/** A book of one part holding these units. */
fun List<PlayUnit>.asBook(): BookUnits = BookUnits(0, 0).also { it.append(0, this) }
