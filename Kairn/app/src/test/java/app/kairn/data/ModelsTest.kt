package app.kairn.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for the models (no device). Every model is written to JSON on disk and read back on every
 * launch, so a round-trip that drops a field is data loss.
 */
class ModelsTest {

    private fun roundTrip(b: Book): Book =
        Book.from(JSONObject(b.toJson().toString())) ?: error("a full record must survive a round-trip: ${b.id}")

    @Test fun `a plain book survives a JSON round-trip`() {
        val before = Book(id = "abc", title = "Alice", author = "Carroll", uri = "content://book/1")
        val after = roundTrip(before)
        assertEquals("abc", after.id)
        assertEquals("Alice", after.title)
        assertEquals("Carroll", after.author)
        assertEquals("content://book/1", after.uri)
        assertNull(after.folder)
        assertNull(after.locator)
        assertEquals(Status.NONE, after.status)
        assertTrue(after.marks.isEmpty())
    }

    @Test fun `reading position, status and prefs survive a round-trip`() {
        val before = Book(
            id = "abc", title = "T", author = "A", uri = "u",
            status = Status.READING, progress = 0.42f, lastRead = 1234L,
            locator = """{"href":"c1.html"}""",
            prefs = ReaderPrefs(theme = ThemeId.SEPIA, fontScale = 1.4, scroll = true, twoPage = true),
        )
        val after = roundTrip(before)
        assertEquals(Status.READING, after.status)
        assertEquals(0.42f, after.progress, 0.0001f)
        assertEquals(1234L, after.lastRead)
        assertEquals("""{"href":"c1.html"}""", after.locator)
        assertEquals(ThemeId.SEPIA, after.prefs?.theme)
        assertEquals(1.4, after.prefs?.fontScale ?: 0.0, 0.0001)
        assertTrue(after.prefs?.scroll == true)
        assertTrue(after.prefs?.twoPage == true)
    }

    @Test fun `notes, highlights and tags are never dropped`() {
        val mark = Mark("m1", "highlight", 0xFFE8B45C.toInt(), "once upon", "my note", """{"href":"c1"}""", 99L)
        val before = Book(id = "abc", title = "T", author = "", uri = "u", marks = listOf(mark))
            .copy(tags = listOf("fantasy", "owned"), collections = listOf("Shelf"))
        val after = roundTrip(before)
        assertEquals(1, after.marks.size)
        assertEquals("my note", after.marks[0].note)
        assertEquals("once upon", after.marks[0].quote)
        assertEquals(0xFFE8B45C.toInt(), after.marks[0].color)
        assertEquals(listOf("fantasy", "owned"), after.tags)
        assertEquals(listOf("Shelf"), after.collections)
    }

    @Test fun `a moved file keeps its id, so position and notes stay attached`() {
        // The whole point of content-hashed ids: the model stores the id, not the location.
        val first = Book(id = "hash", title = "T", author = "", uri = "content://old/location")
        val second = first.copy(uri = "content://new/location")
        assertEquals(first.id, roundTrip(second).id)
        assertEquals("content://new/location", roundTrip(second).uri)
    }

    @Test fun `settings survive a round-trip including folders and defaults`() {
        val before = AppSettings(
            theme = ThemeId.BLACK, autoSwitch = true, autoDetect = false, onboarded = true,
            folders = listOf(WatchedFolder("content://tree/1", "Books", enabled = false)),
            shelves = listOf("Shelf A"), extraTags = listOf("tag"),
            lastBackup = 555L, lastBackupName = "kairn.zip",
            defaults = ReaderPrefs(theme = ThemeId.LIGHT, justify = true),
        )
        val after = AppSettings.from(JSONObject(before.toJson().toString()))
        assertEquals(ThemeId.BLACK, after.theme)
        assertTrue(after.autoSwitch)
        assertTrue(!after.autoDetect)
        assertTrue(after.onboarded)
        assertEquals(1, after.folders.size)
        assertEquals("Books", after.folders[0].name)
        assertTrue(!after.folders[0].enabled)
        assertEquals(listOf("Shelf A"), after.shelves)
        assertEquals(555L, after.lastBackup)
        assertEquals("kairn.zip", after.lastBackupName)
        assertEquals(ThemeId.LIGHT, after.defaults.theme)
        assertTrue(after.defaults.justify)
    }

    @Test fun `the resume card setting survives a round-trip and defaults on for old files`() {
        // The card is new: a file written before it existed has no key, and its absence must read as the
        // default (on), not as a choice nobody made. The off state must survive a save, or the switch in
        // Settings would silently do nothing on the next launch.
        val before = AppSettings(resumeCard = false)
        val after = AppSettings.from(JSONObject(before.toJson().toString()))
        assertTrue(!after.resumeCard)
        val old = AppSettings.from(JSONObject("{}"))
        assertTrue("a file with no resumeCard key gets the card", old.resumeCard)
    }

    @Test fun `an older settings file without the new keys still loads`() {
        // Forward compatibility: a file written before autoDetect existed must not crash or lose data.
        val old = JSONObject("""{"theme":"SEPIA","keepScreenOn":false,"shelves":["X"]}""")
        val s = AppSettings.from(old)
        assertEquals(ThemeId.SEPIA, s.theme)
        assertTrue(!s.keepScreenOn)
        assertEquals(listOf("X"), s.shelves)
        assertTrue("a new key must fall back to its default", s.autoDetect)
    }

    @Test fun `annotations export as markdown with quotes and notes`() {
        val b = Book(
            id = "1", title = "Alice", author = "Carroll", uri = "u",
            marks = listOf(
                Mark("m1", "highlight", 0, "Down the rabbit-hole", "", "{}", 1L),
                Mark("m2", "bookmark", 0, "Chapter 2", "", "{}", 2L),
            ),
        )
        val md = b.annotationsMarkdown()
        assertTrue(md.contains("# Alice"))
        assertTrue(md.contains("*Carroll*"))
        assertTrue(md.contains("> Down the rabbit-hole"))
        assertTrue(md.contains("Bookmark"))
    }

    @Test fun `a record with no id or uri is rejected instead of silently vanishing`() {
        // reload() is mapNotNull { Book.from(...) }: a missing id must reject the record, not throw.
        assertNull(Book.from(JSONObject("""{"title":"T","uri":"u"}""")))
        assertNull(Book.from(JSONObject("""{"id":"x","title":"T"}""")))
        assertNull(Mark.from(JSONObject("""{"kind":"highlight","quote":"no id, no locator"}""")))
    }

    @Test fun `one malformed mark does not take the book with it`() {
        val o = JSONObject(
            """{"id":"x","title":"T","uri":"u","marks":[
                 {"kind":"highlight","quote":"lost"},
                 {"id":"m2","kind":"highlight","quote":"kept","locator":"{}"}
               ]}"""
        )
        val b = Book.from(o)!!
        assertEquals(1, b.marks.size)
        assertEquals("kept", b.marks[0].quote)
    }

    @Test fun `a corrupt locator string does not crash the book load`() {
        val o = JSONObject("""{"id":"x","title":"T","uri":"u","locator":"not json at all"}""")
        val b = Book.from(o)!!
        assertEquals("not json at all", b.locator)   // kept verbatim; never thrown away
    }

    /** The typeface survives the record, and an older record without one falls back to the default. */
    @Test fun reader_prefs_keep_the_typeface_and_tolerate_its_absence() {
        val p = ReaderPrefs(fontFamily = "serif")
        assertEquals("serif", ReaderPrefs.from(p.toJson()).fontFamily)
        val old = p.toJson().also { it.remove("fontFamily") }
        assertNull(ReaderPrefs.from(old).fontFamily)
        val explicitNone = p.toJson().put("fontFamily", org.json.JSONObject.NULL)
        assertNull(ReaderPrefs.from(explicitNone).fontFamily)
    }

    /** The reader's bar: what is hidden survives a save, and a bar item this version does not know is ignored. */
    @Test fun `the hidden bar items survive a round-trip`() {
        val before = AppSettings(barHidden = setOf(BarItem.READ_ALOUD, BarItem.NOTES))
        val after = AppSettings.from(JSONObject(before.toJson().toString()))
        assertEquals(setOf(BarItem.READ_ALOUD, BarItem.NOTES), after.barHidden)
    }

    @Test fun `the accent survives a round-trip and an unknown one falls back to mint`() {
        val before = AppSettings(accent = Accent.OCEAN)
        assertEquals(Accent.OCEAN, AppSettings.from(JSONObject(before.toJson().toString())).accent)
        // A file written by a build that had an accent this one does not know must not lose every other setting.
        val odd = JSONObject().put("accent", "ULTRAVIOLET").put("glass", false)
        val after = AppSettings.from(odd)
        assertEquals(Accent.MINT, after.accent)
        assertTrue("the rest of the file is still read", !after.glass)
    }

    @Test fun `an unknown bar item in the file is skipped, not fatal`() {
        val raw = JSONObject().put("barHidden", org.json.JSONArray(listOf("SEARCH", "TELEPATHY")))
        val s = AppSettings.from(raw)
        assertEquals(setOf(BarItem.SEARCH), s.barHidden)
    }

    @Test fun `no bar setting at all means every item is visible`() {
        assertEquals(emptySet<BarItem>(), AppSettings.from(JSONObject()).barHidden)
    }

    /** The arrangement survives a save, and an item this version does not know is dropped rather than kept. */
    @Test fun `the bar order survives a round-trip`() {
        val arranged = listOf(BarItem.AUTO_SCROLL, BarItem.READ_ALOUD, BarItem.DISPLAY, BarItem.CONTENTS, BarItem.NOTES, BarItem.SEARCH)
        val after = AppSettings.from(JSONObject(AppSettings(barOrder = arranged).toJson().toString()))
        assertEquals(arranged, after.barOrder)
    }

    @Test fun `a bar item missing from the saved order is appended, never dropped`() {
        // What an older file looks like to a release that knows one more item.
        val saved = JSONObject().put("barOrder", org.json.JSONArray(listOf("READ_ALOUD", "CONTENTS")))
        val order = AppSettings.from(saved).barOrder
        assertEquals(listOf(BarItem.READ_ALOUD, BarItem.CONTENTS), order.take(2))
        assertEquals(BarItem.entries.toSet(), order.toSet())
    }

    @Test fun `no bar order at all means the default order`() {
        assertEquals(BarItem.DEFAULT_ORDER, AppSettings.from(JSONObject()).barOrder)
    }

    /**
     * The lens setting: a number now, not a switch. It must survive a save, a file written for the switch must
     * still read back as fully on or fully off, and a file written before the lens existed must read as liquid -
     * the flowing glass is the default, and an absent key is not an opt-out.
     */
    @Test fun `the glass flow survives a round-trip and migrates the old switch`() {
        val before = AppSettings(glassFlow = 0.35f)
        val after = AppSettings.from(JSONObject(before.toJson().toString()))
        assertEquals("the chosen flow was lost", 0.35f, after.glassFlow, 0.001f)
        assertEquals(
            "an old Still file must read as no flow",
            0f, AppSettings.from(JSONObject().put("liquidGlass", false)).glassFlow, 0.001f,
        )
        assertEquals(
            "an old Liquid file must read as full flow",
            1f, AppSettings.from(JSONObject().put("liquidGlass", true)).glassFlow, 0.001f,
        )
        assertEquals(
            "a file without either key must not turn the motion off",
            1f, AppSettings.from(JSONObject()).glassFlow, 0.001f,
        )
    }

    @Test fun `recent searches survive a round-trip and load bounded`() {
        val before = AppSettings(recentSearches = listOf("piranesi", "clarke"))
        val after = AppSettings.from(JSONObject(before.toJson().toString()))
        assertEquals(listOf("piranesi", "clarke"), after.recentSearches)
        val junk = JSONObject("""{"recentSearches":["a"," a ","","b","c","d","e","f"]}""")
        assertEquals(listOf("a", "b", "c", "d", "e"), AppSettings.from(junk).recentSearches)
    }
}
