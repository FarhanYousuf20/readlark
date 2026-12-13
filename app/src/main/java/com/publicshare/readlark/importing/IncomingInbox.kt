// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands a share from [com.publicshare.readlark.ShareTargetActivity] to MainActivity inside the
 * process. Nothing travels in intent extras between the two, so another app cannot ask
 * MainActivity to import something by sending it an intent; and large shared text never meets
 * the Binder size limit.
 */
@Singleton
class IncomingInbox @Inject constructor() {
    private val pending = AtomicReference<IncomingShare?>(null)

    fun post(share: IncomingShare) = pending.set(share)

    fun take(): IncomingShare? = pending.getAndSet(null)
}

/** Text shared into the app, waiting for the Paste screen (P3-08) to take it. */
@Singleton
class PasteDraft @Inject constructor() {
    private val text = AtomicReference<String?>(null)

    fun put(value: String) = text.set(value)

    fun take(): String? = text.getAndSet(null)
}
