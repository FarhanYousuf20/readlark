// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.importing

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.publicshare.readlark.data.AppStorage
import com.publicshare.readlark.data.library.LibraryDatabase
import com.publicshare.readlark.data.library.SourceType
import com.publicshare.readlark.testing.FakeClock
import com.publicshare.readlark.text.DocSha
import com.publicshare.readlark.ui.screens.paste.PASTE_LIMIT
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** U28 (F01): 500,000 characters save, 500,001 do not; the same text twice is one book. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PasteSaverTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java)
        .allowMainThreadQueries().build()
    private val storage = AppStorage(context)
    private val saver = PasteSaver(storage, db.library(), FakeClock())

    @After fun close() {
        db.close()
        storage.libraryDir.deleteRecursively()
    }

    @Test fun u28TheLimitSavesAndOneMoreDoesNot() = runTest {
        val atLimit = "a".repeat(PASTE_LIMIT)
        val saved = saver.save(atLimit, "") as PasteOutcome.Saved
        assertEquals(PASTE_LIMIT.toLong(), File(storage.libraryDir, "${saved.docSha}.txt").length())
        assertEquals(PasteOutcome.TooLong, saver.save("b".repeat(PASTE_LIMIT + 1), ""))
    }

    @Test fun theTextIsStoredUnderItsHashWithItsTitle() = runTest {
        val text = "The Lamp at Night\nDr. Hale lit the lamp."
        val saved = saver.save(text, "") as PasteOutcome.Saved
        assertEquals(DocSha.ofPaste(text), saved.docSha)
        val doc = db.library().get(saved.docSha)!!
        assertEquals("The Lamp at Night", doc.title)
        assertEquals(SourceType.PASTE, doc.sourceType)
        assertEquals(text, File(storage.libraryDir, "${saved.docSha}.txt").readText())
        val titled = saver.save("Other text.", " My title ") as PasteOutcome.Saved
        assertEquals("My title", db.library().get(titled.docSha)!!.title)
    }

    @Test fun theSameTextTwiceIsOneBook() = runTest {
        val first = saver.save("Same words.", "") as PasteOutcome.Saved
        val second = saver.save("Same words.", "Another title") as PasteOutcome.Saved
        assertEquals(first.docSha, second.docSha)
        assertTrue(second.alreadyInLibrary)
        assertEquals(1, storage.libraryDir.listFiles { f -> f.name.endsWith(".txt") }!!.size)
    }

    @Test fun blankTextIsNotSaved() = runTest {
        assertEquals(PasteOutcome.TooLong, saver.save("   \n ", ""))
    }
}
