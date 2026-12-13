// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.playback

/**
 * Marks the handler of a listener's own command (a tap on Play, a headset button): the only kind
 * of function that may call `play()` or set `playWhenReady = true` (I5). Lint's `AutoPlay` check
 * fails the build anywhere else. Lambdas inside the function count as the function.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.SOURCE)
annotation class UserCommand
