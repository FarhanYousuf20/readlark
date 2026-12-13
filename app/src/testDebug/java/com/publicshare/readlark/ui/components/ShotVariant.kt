// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.ui.components

/** The three recordings every component gets (P1-06): light, dark and font scale 2.0. */
enum class ShotVariant(val dark: Boolean, val fontScale: Float) {
    Light(dark = false, fontScale = 1f),
    Dark(dark = true, fontScale = 1f),
    Font200(dark = false, fontScale = 2f),
}
