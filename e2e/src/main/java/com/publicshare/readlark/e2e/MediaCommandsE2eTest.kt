// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.e2e

import android.content.ComponentName
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * A5 AT-08 and T-05: this APK is another app. Its MediaController may play, pause and seek, like a
 * headset or car; it may not load a book, put its own media in the player, or change speed or
 * volume. The app's own commands are refused. (Playing and seeking a loaded book from here are
 * added in P4-08d, when the Reader can load one.)
 */
@RunWith(AndroidJUnit4::class)
class MediaCommandsE2eTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var controller: MediaController? = null

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    @After fun release() {
        onMain { controller?.release() }
    }

    @Test fun anotherAppCanPlayAndSeekButNeverLoadOrChangeSettings() {
        val token = SessionToken(instrumentation.context, ComponentName(APP, "$CODE.playback.PlaybackService"))
        val c = MediaController.Builder(instrumentation.context, token).buildAsync().get(WAIT_S, TimeUnit.SECONDS)
        controller = c
        onMain {
            // Seek commands appear only once a book is loaded (the player offers none on an empty
            // playlist): P4-08d checks them with a loaded book.
            assertTrue("may play and pause", c.isCommandAvailable(Player.COMMAND_PLAY_PAUSE))
            listOf(
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_SET_SPEED_AND_PITCH,
                Player.COMMAND_SET_VOLUME,
            ).forEach { assertFalse("may not use $it", c.isCommandAvailable(it)) }
        }
        val load = SessionCommand("$CODE.playback.LOAD", Bundle.EMPTY)
        assertFalse(onMain { c.isSessionCommandAvailable(load) })
        val result = onMain { c.sendCustomCommand(load, Bundle().apply { putString("docSha", ANY_DOC) }) }
            .get(WAIT_S, TimeUnit.SECONDS)
        assertEquals(SessionError.ERROR_PERMISSION_DENIED, result.resultCode)

        onMain { c.setMediaItem(MediaItem.fromUri("file:///sdcard/Download/anything.pdf")) } // ignored
        SystemClock.sleep(SETTLE_MS)
        assertEquals("nothing from another app reaches the player", 0, onMain { c.mediaItemCount })
        assertTrue("no book data in another app's session extras (A6)", onMain { c.sessionExtras.isEmpty })
    }

    private companion object {
        const val WAIT_S = 30L
        const val SETTLE_MS = 1_000L
        val ANY_DOC = "0".repeat(64) // a docSha's shape: 64 hex digits
    }
}
