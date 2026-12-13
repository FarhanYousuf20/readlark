// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.navigation

import androidx.annotation.StringRes

/** A way out of a placeholder screen: to another route, or opening a sheet. */
class PlaceholderLink(@param:StringRes val label: Int, val onClick: () -> Unit)
