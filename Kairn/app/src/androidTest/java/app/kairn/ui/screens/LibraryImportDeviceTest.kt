package app.kairn.ui.screens

import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kairn.KairnApp
import app.kairn.data.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A book arrives the way every book arrives: `importShared` copies the file into the app's own directory
 * and reads the OPF for a title, an author, a word count and a cover. Everything under it - Readium opening
 * the zip, `saveCover` writing a JPEG, the thumbnail decode, the record landing in `data/books` - is the
 * platform's, so none of it runs in the JVM suite.
 *
 * Left behind on purpose: the book stays in the app's library, which is what makes a populated shelf
 * capturable with `adb exec-out screencap` afterwards. That is the half of this no assertion can see.
 */
@RunWith(AndroidJUnit4::class)
class LibraryImportDeviceTest {

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app: KairnApp get() = inst.targetContext.applicationContext as KairnApp

    @Test fun a_book_imported_on_the_device_lands_with_its_metadata_and_its_cover() {
        val staged = CoverEpub.write(inst.targetContext.cacheDir)

        val book: Book = runBlocking { app.library.importShared(Uri.fromFile(staged)) }

        assertFalse("the import marked the book broken", book.broken)
        assertEquals("A Cover To Scale", book.title)
        assertEquals("A Fixture", book.author)
        assertTrue("no word count was measured", book.words > 0)
        // A private copy, not the file we handed it: the source may be another app's, and a grant is not a
        // place to point a record at.
        assertTrue("uri is ${book.uri}", book.uri.startsWith(Uri.fromFile(app.store.copiesDir).toString()))
        assertTrue("the record never reached the library", app.store.get(book.id) != null)

        // The cover is written during the import; the thumbnail is backfilled afterwards, so wait for it.
        val cover = app.store.coverFile(book.id)
        val thumb = app.store.thumbFile(book.id)
        val end = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < end && !thumb.exists()) {
            runBlocking { app.library.backfillThumbs() }
            if (!thumb.exists()) SystemClock.sleep(500)
        }
        assertTrue("no cover was written", cover.exists() && cover.length() > 0)
        assertTrue("no thumbnail was backfilled", thumb.exists() && thumb.length() > 0)
        // The point of the thumbnail is its size, and the point of the sample is that a 1200px cover does
        // not become a 1200px decode: bounds only, so this reads the real JPEG the phone wrote.
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(thumb.path, bounds)
        assertTrue("thumbnail is ${bounds.outWidth}px wide", bounds.outWidth in 1..320)
        assertTrue("thumbnail is ${thumb.length()} bytes", thumb.length() < 200_000)
        assertEquals(book.id, app.store.findByUri(book.uri)?.id)
    }
}
