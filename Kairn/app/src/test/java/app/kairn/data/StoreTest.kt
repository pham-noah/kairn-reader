package app.kairn.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** JVM tests for the Store against a temp dir (Store.forTesting), no device. */
class StoreTest {

    /**
     * The thumbnail backfill decodes a power-of-two sample of the cover, not the cover. A 3000px cover is
     * 36 MB decoded and the thumbnail is 320 px wide; the sample is what keeps a large library from running
     * out of heap in the background. Checked as arithmetic because the failure it prevents is memory, which
     * is not something a test can look at.
     */
    @Test fun a_cover_decodes_to_the_thumbnail_width_not_the_cover_width() {
        assertEquals(8, thumbSample(3000))       // 375 px, the first sample that is still >= 320
        assertEquals(2, thumbSample(640))        // 320 px exactly
        assertEquals(1, thumbSample(320))        // already the target
        assertEquals(1, thumbSample(0))          // a bounds decode that failed
        for (w in listOf(320, 321, 639, 640, 641, 1024, 4096)) {
            val px = w / thumbSample(w)
            assertTrue("$w px decoded to $px", px >= THUMB_WIDTH || w < THUMB_WIDTH)
        }
    }

    @get:Rule val tmp = TemporaryFolder()

    /**
     * A Store that has already done its first read. `load()` is what the app runs off the main thread at
     * startup, and `addBook`/`scan` BLOCK on it - so a test that skipped this would hang rather than fail.
     */
    private fun store() = Store.forTesting(tmp.root).also { runBlocking { it.load() } }

    @Test fun `a position save writes only the sidecar, and a reload puts it back on the record`() {
        val s = store()
        s.put(Book(id = "a", title = "T", author = "", uri = "u", marks = listOf(Mark("m1", "highlight", 0, "q", "", "{}", 1L))))
        s.flush()
        val record = File(s.booksDir, "a.json").readText()
        s.savePosition("a") { it.copy(locator = "{\"href\":\"c1\"}", progress = 0.5f, lastRead = 42L, status = Status.READING) }
        s.flush()
        assertEquals("the record must not be rewritten by a page turn", record, File(s.booksDir, "a.json").readText())
        assertTrue("the sidecar holds the position", File(s.posDir, "a.json").exists())
        assertEquals(0.5f, s.get("a")!!.progress)
        s.reload()
        assertEquals("a cold read restores the position", 0.5f, s.get("a")!!.progress)
        assertEquals(Status.READING, s.get("a")!!.status)
        assertEquals("the mark is still there", 1, s.get("a")!!.marks.size)
    }

    @Test fun `removing a book takes its sidecar with it`() {
        val s = store()
        s.put(Book(id = "a", title = "T", author = "", uri = "u"))
        s.savePosition("a") { it.copy(progress = 0.3f) }
        s.flush()
        assertTrue(File(s.posDir, "a.json").exists())
        s.remove("a")
        s.flush()
        assertTrue("no position may outlive its book", !File(s.posDir, "a.json").exists())
    }

    @Test fun `a copy is ours only inside the imported folder`() {
        val s = store()
        assertTrue(s.isOwnCopy(File(s.copiesDir, "a.epub")))
        assertTrue("a Wi-Fi upload sits one level down and is still ours", s.isOwnCopy(File(File(s.copiesDir, "wifi"), "a.epub")))
        assertFalse(s.isOwnCopy(File(tmp.root, "a.epub")))
        assertFalse("a path that climbs out of the folder is not ours", s.isOwnCopy(File(s.copiesDir, "../a.epub")))
        assertFalse(s.isOwnCopy(s.copiesDir))
    }

    /**
     * Removing a book used to leave its EPUB on disk for ever: the record, the sidecar, the cover and the thumb
     * all went, the file did not, because it lives outside data/ where nothing looked.
     */
    @Test fun `removing a book deletes the copy the app made, and nothing else`() {
        val s = store()
        val mine = File(s.copiesDir, "a.epub").apply { writeText("mine") }
        val uploaded = File(File(s.copiesDir, "wifi"), "b.epub").apply { parentFile!!.mkdirs(); writeText("wifi") }
        val theirs = File(tmp.root, "elsewhere.epub").apply { writeText("theirs") }
        s.put(Book(id = "a", title = "T", author = "", uri = mine.toURI().toString()))
        s.put(Book(id = "b", title = "T", author = "", uri = uploaded.toURI().toString()))
        s.put(Book(id = "c", title = "T", author = "", uri = theirs.toURI().toString()))
        s.remove("a")
        s.remove("b")
        s.remove("c")
        s.flush()
        assertFalse("the copy goes with its book", mine.exists())
        assertFalse("so does one an upload put in a subfolder", uploaded.exists())
        assertTrue("a file the reader chose is never deleted", theirs.exists())
    }

    @Test fun `an atomic write replaces the record and leaves no temp file behind`() {
        val f = File(tmp.root, "settings.json")
        Store.writeAtomic(f, "one")
        Store.writeAtomic(f, "two")
        assertEquals("two", f.readText())
        assertEquals("no .tmp may survive a successful write", 0, tmp.root.listFiles().orEmpty().count { it.name.endsWith(".tmp") })
    }

    @Test fun `a queued write lands on disk, and flush waits for it`() {
        val s = store()
        s.put(Book(id = "a", title = "T", author = "", uri = "u"))
        s.flush()
        assertTrue("the record file must exist", File(s.booksDir, "a.json").exists())
        assertTrue(s.books.value.any { it.id == "a" })
    }

    @Test fun `ten updates coalesce into the newest snapshot`() {
        val s = store()
        s.put(Book(id = "a", title = "0", author = "", uri = "u"))
        for (i in 1..10) s.update("a") { it.copy(title = "$i") }
        s.flush()
        assertEquals("10", s.get("a")?.title)
        assertEquals("10", Book.from(JSONObject(File(s.booksDir, "a.json").readText()))!!.title)
    }

    @Test fun `an unchanged record is not rewritten`() {
        val s = store()
        val b = Book(id = "a", title = "T", author = "", uri = "u")
        s.put(b); s.flush()
        val f = File(s.booksDir, "a.json")
        val before = f.lastModified()
        Thread.sleep(30)
        s.put(b)                       // identical record
        s.flush()
        assertEquals("no write for an identical record", before, f.lastModified())
    }

    @Test fun `a delete is not overtaken by a pending write for the same file`() {
        val s = store()
        s.put(Book(id = "a", title = "T", author = "", uri = "u"))
        s.remove("a")
        s.flush()
        assertTrue("the file must not come back", !File(s.booksDir, "a.json").exists())
        assertTrue(s.books.value.none { it.id == "a" })
    }

    @Test fun `saving an unchanged settings value writes nothing`() {
        val s = store()
        s.saveSettings { it.copy(theme = ThemeId.LIGHT) }
        s.flush()
        val f = File(s.root, "settings.json")
        assertTrue(f.exists())
        val before = f.lastModified()
        Thread.sleep(30)
        s.saveSettings { it }          // identical value
        s.flush()
        assertEquals(before, f.lastModified())
    }

    /**
     * The library draws a placeholder until the first read finishes. An EMPTY library emits nothing on
     * `books` (the flow de-duplicates equal values), so that finishing has to be observable on its own -
     * otherwise a first run stays on the placeholder instead of reaching the empty state.
     */
    @Test fun `the load gate flips once the first read is done`() {
        val s = Store.forTesting(tmp.root)
        assertFalse("not loaded before the first read", s.loaded.value)
        runBlocking { s.load() }
        assertTrue("loaded after the first read", s.loaded.value)
    }

    /**
     * A book that leaves the library takes its cached files with it. This used to be one nullable field
     * assigned from KairnApp: if that assignment were ever lost, a removed book's search dump and positions
     * stayed on disk with nothing to say so. Now every cache registers, and this holds the contract.
     */
    @Test fun `removing a book tells every registered listener, before the record goes`() {
        val s = store()
        val seen = mutableListOf<String>()
        var recordWasStillReadable = false
        s.onBookRemoved { id ->
            seen += "search:$id"
            recordWasStillReadable = s.get(id) != null
        }
        s.onBookRemoved { id -> seen += "positions:$id" }
        s.put(Book(id = "x", title = "T", author = "", uri = "u"))

        s.remove("x")

        assertEquals(listOf("search:x", "positions:x"), seen)
        assertTrue("a listener may still need the record", recordWasStillReadable)
        assertTrue("and the record is gone afterwards", s.get("x") == null)
    }

    /** Nothing registered, nothing to tell: a removal must not depend on anyone listening. */
    @Test fun `removing a book with no listeners is quiet`() {
        val s = store()
        s.put(Book(id = "y", title = "T", author = "", uri = "u"))

        s.remove("y")

        assertTrue(s.get("y") == null)
    }

    /** R-10 keeps the settings per book until the reader says otherwise: one tap, every record, on disk too. */
    @Test fun `applyPrefsToAll writes every book and a cold read agrees`() {
        val s = store()
        s.put(Book(id = "a", title = "A", author = "", uri = "ua"))
        s.put(Book(id = "b", title = "B", author = "", uri = "ub"))
        s.put(Book(id = "c", title = "C", author = "", uri = "uc", prefs = ReaderPrefs(theme = ThemeId.SEPIA)))
        val mine = ReaderPrefs(theme = ThemeId.BLACK, fontScale = 1.3, scroll = true)
        s.applyPrefsToAll(mine)
        s.flush()
        assertEquals("every book in memory", 3, s.books.value.count { it.prefs == mine })
        s.reload()
        assertEquals("and every record on disk", 3, s.books.value.count { it.prefs == mine })
    }

    /** A setting the book already has is not rewritten: the queue must not fire for three identical books. */
    @Test fun `applyPrefsToAll leaves a book that already matches alone`() {
        val s = store()
        val mine = ReaderPrefs(theme = ThemeId.SEPIA)
        s.put(Book(id = "a", title = "A", author = "", uri = "ua", prefs = mine))
        s.flush()
        val before = File(s.booksDir, "a.json").lastModified()
        s.applyPrefsToAll(mine)
        s.flush()
        assertEquals(before, File(s.booksDir, "a.json").lastModified())
    }
}
