package app.kairn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Covers the two things that protect the restore path: rejecting a file that is not a Kairn backup BEFORE
 * anything is deleted, and merging a book without losing a mark.
 */
class BackupTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun zipOf(vararg names: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            names.forEach { z.putNextEntry(ZipEntry(it)); z.write("x".toByteArray()); z.closeEntry() }
        }
        return out.toByteArray()
    }

    private fun book(id: String, title: String, lastRead: Long, vararg markIds: String) = Book(
        id = id, title = title, author = "", uri = "u", lastRead = lastRead,
        marks = markIds.map { Mark(it, "highlight", 0, "q-$it", "", "{}", 1L) },
    )

    private fun backupish(vararg names: String) = isKairnBackup(zipEntryNames(ByteArrayInputStream(zipOf(*names))))

    @Test fun `a Kairn backup is recognised by its data entries`() {
        assertTrue(backupish("data/settings.json", "data/books/abc.json"))
    }

    @Test fun `an empty-library backup is still accepted`() {
        // Only settings.json: a backup of a library with no books is legitimate and must not be rejected.
        assertTrue(backupish("data/settings.json"))
    }

    @Test fun `a file that is not a zip is rejected, so nothing gets deleted for it`() {
        assertTrue(!isKairnBackup(zipEntryNames(ByteArrayInputStream("this is not a zip at all".toByteArray()))))
    }

    @Test fun `a zip with no data entries is rejected`() {
        assertTrue(!backupish("holiday/photos.jpg"))
    }

    @Test fun `merging unions the marks and takes the newer record`() {
        val target = File(tmp.root, "abc.json")
        target.writeText(book("abc", "Mine", 100L, "m1").toJson().toString())
        val incoming = book("abc", "Theirs", 200L, "m2").toJson().toString().toByteArray()
        mergeBook(target, incoming, replace = false)
        val merged = Book.from(org.json.JSONObject(target.readText()))!!
        assertEquals(2, merged.marks.size)                       // nothing lost from either side
        assertEquals(setOf("m1", "m2"), merged.marks.map { it.id }.toSet())
        assertEquals("Theirs", merged.title)                     // newer lastRead wins
    }

    /**
     * The records are not the clock. Reading edits the sidecar and never the record, so two devices that both
     * read the same book leave records saying lastRead = 0 and the merge has to hand the win to this phone.
     * The sidecars are the clock: whoever read it last keeps the record.
     */
    @Test fun `the sidecar decides which record wins, not the record's own lastRead`() {
        val target = File(tmp.root, "abc.json")
        target.writeText(book("abc", "Mine", 0L, "m1").toJson().toString())
        val incoming = book("abc", "Theirs", 0L, "m2").toJson().toString().toByteArray()

        // Both records claim lastRead = 0; the archive's sidecar says it was read an hour ago, ours says a week.
        mergeBook(target, incoming, replace = false,
            mineReadAt = 1_000L, theirsReadAt = 2_000L)
        assertEquals("Theirs", Book.from(org.json.JSONObject(target.readText()))!!.title)

        // And the other way round: the record on this phone is the one that was read last, despite its zero.
        val target2 = File(tmp.root, "def.json")
        target2.writeText(book("def", "Mine", 0L, "m1").toJson().toString())
        mergeBook(target2, book("def", "Theirs", 0L, "m2").toJson().toString().toByteArray(),
            replace = false, mineReadAt = 3_000L, theirsReadAt = 2_000L)
        assertEquals("Mine", Book.from(org.json.JSONObject(target2.readText()))!!.title)
    }

    @Test fun `an existing mark is not duplicated by a re-import`() {
        val target = File(tmp.root, "abc.json")
        target.writeText(book("abc", "Mine", 100L, "m1").toJson().toString())
        mergeBook(target, book("abc", "Mine", 100L, "m1").toJson().toString().toByteArray(), replace = false)
        assertEquals(1, Book.from(org.json.JSONObject(target.readText()))!!.marks.size)
    }

    @Test fun `an unreadable incoming record never overwrites ours`() {
        val target = File(tmp.root, "abc.json")
        val mine = book("abc", "Mine", 100L, "m1").toJson().toString()
        target.writeText(mine)
        mergeBook(target, "not json".toByteArray(), replace = false)
        assertEquals(mine, target.readText())
    }

    @Test fun `a truncated archive does not validate, so a replace cannot delete for it`() {
        val whole = zipOf("data/settings.json", "data/books/abc.json")
        val f = File(tmp.root, "backup.zip")
        f.writeBytes(whole)
        assertTrue("a whole archive reads entry by entry", zipContents(f).any { it.name == "data/books/abc.json" })
        // A killed backup: the tail, and with it the central directory, never made it to disk.
        f.writeBytes(whole.copyOf(whole.size / 2))
        assertTrue("a half-written backup must not validate", runCatching { zipContents(f) }.isFailure)
    }

    @Test fun `a restored record goes through the writer, not straight to the file`() {
        val target = File(tmp.root, "abc.json")
        target.writeText("untouched")
        val calls = mutableListOf<String>()
        mergeBook(target, book("abc", "Theirs", 1L, "m9").toJson().toString().toByteArray(),
            replace = true, write = { f, t -> calls += t; Store.writeAtomic(f, t) })
        assertEquals("the queued writer owns the write", 1, calls.size)
        assertEquals("Theirs", Book.from(org.json.JSONObject(target.readText()))!!.title)
    }

    @Test fun `replace mode overwrites unconditionally`() {
        val target = File(tmp.root, "abc.json")
        target.writeText(book("abc", "Mine", 100L, "m1").toJson().toString())
        mergeBook(target, book("abc", "Theirs", 1L, "m9").toJson().toString().toByteArray(), replace = true)
        val after = Book.from(org.json.JSONObject(target.readText()))!!
        assertEquals("Theirs", after.title)
        assertEquals(listOf("m9"), after.marks.map { it.id })
    }
}
