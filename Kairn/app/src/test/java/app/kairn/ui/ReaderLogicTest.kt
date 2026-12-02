package app.kairn.ui

import app.kairn.data.Mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM tests for the reader arithmetic: no device, no Readium. */
class ReaderLogicTest {

    private fun pace(words: Long, positions: Int) = ReaderLogic.Pace(words, positions)

    @Test fun no_estimate_until_the_pace_and_positions_are_known() {
        assertNull(ReaderLogic.minutesLeft(pace(0, 0), 100, 0.2f))
        assertNull(ReaderLogic.minutesLeft(pace(900, 0), 100, 0.2f))
        assertNull(ReaderLogic.minutesLeft(pace(900, 5), 0, 0.2f))
    }

    @Test fun a_tenth_of_the_way_through_is_a_tenth_of_the_words_left() {
        // 900 words across 5 positions = 180 words each; 100 positions in the book = 18,000 words total.
        // At 10% read, 16,200 words remain: 67.5 minutes at 240 wpm.
        assertEquals(67, ReaderLogic.minutesLeft(pace(900, 5), 100, 0.1f))
    }

    @Test fun progress_is_clamped_so_a_bad_value_cannot_go_negative() {
        assertEquals(0, ReaderLogic.minutesLeft(pace(900, 5), 100, 1.7f))
        assertEquals(75, ReaderLogic.minutesLeft(pace(900, 5), 100, -3f))   // clamped to 0: the whole book is left
    }

    /**
     * A title page is 20 words across one position: deriving the pace from the chapter on screen moved
     * "min left" by an hour on a single tap, so a small chapter must not count.
     */
    @Test fun a_title_page_is_ignored_instead_of_swinging_the_estimate() {
        assertEquals(ReaderLogic.Pace(), ReaderLogic.Pace().add(20, 1))
        assertEquals(pace(900, 5), pace(900, 5).add(20, 1))
    }

    @Test fun a_second_real_chapter_moves_the_estimate_smoothly() {
        val both = ReaderLogic.Pace().add(900, 5).add(850, 5)
        assertEquals(pace(1750, 10), both)
        // 175 words per position over 100 positions at 0% read: 17,500 words, 72 minutes at 240 wpm.
        assertEquals(72, ReaderLogic.minutesLeft(both, 100, 0f))
    }

    @Test fun deleting_removes_only_the_named_mark() {
        val a = Mark("a", "highlight", 1, "q", "", "{}", 1)
        val b = Mark("b", "note", 2, "q", "n", "{}", 2)
        assertEquals(listOf(b), ReaderLogic.withoutMark(listOf(a, b), "a"))
        assertEquals(listOf(a, b), ReaderLogic.withoutMark(listOf(a, b), "missing"))
    }

    @Test fun a_chapter_has_a_bookmark_only_when_one_sits_in_it() {
        fun hrefOf(m: Mark) = m.locator
        val inChapter = Mark("1", "bookmark", 1, "", "", "ch2", 0)
        val elsewhere = Mark("2", "bookmark", 1, "", "", "ch1", 0)
        val highlightHere = Mark("3", "highlight", 1, "q", "", "ch2", 0)
        assertTrue(ReaderLogic.chapterHasBookmark(listOf(elsewhere, inChapter), "ch2", ::hrefOf))
        assertFalse(ReaderLogic.chapterHasBookmark(listOf(elsewhere, highlightHere), "ch2", ::hrefOf))
    }

    /**
     * A resource the positions scan did not cover the way the content service reads it reports an absurd
     * words-per-position (60,000 words over 120 positions). Extrapolated across the book that is "31 hours
     * left" on a novel, which is exactly the number this band exists to refuse.
     */
    @Test fun an_absurd_ratio_is_refused_instead_of_extrapolated() {
        assertEquals(ReaderLogic.Pace(), ReaderLogic.Pace().add(600_000, 120))
        assertEquals(pace(900, 5), pace(900, 5).add(600_000, 120))
    }

    @Test fun one_position_cannot_describe_a_ratio() {
        assertEquals(ReaderLogic.Pace(), ReaderLogic.Pace().add(400, 1))
    }

    @Test fun the_accumulated_ratio_stays_inside_the_plausible_band() {
        val wide = pace(500_000, 100)                     // 5,000 words a position: past the ceiling
        assertEquals(ReaderLogic.MAX_WORDS_PER_POSITION, wide.wordsPerPosition)
        assertEquals((100 * ReaderLogic.MAX_WORDS_PER_POSITION).toInt() / ReaderLogic.WPM, ReaderLogic.minutesLeft(wide, 100, 0f))
    }

    /** The exact path: no ratio, so no band and no extrapolation - just the book's own word count. */
    @Test fun minutes_left_from_the_books_own_word_count() {
        assertNull(ReaderLogic.minutesLeftInBook(0, 0.5f))
        assertEquals(0, ReaderLogic.minutesLeftInBook(120_000, 1f))
        assertEquals(250, ReaderLogic.minutesLeftInBook(120_000, 0.5f))   // 60,000 words at 240 wpm
        assertEquals(500, ReaderLogic.minutesLeftInBook(120_000, 0f))
        assertEquals(0, ReaderLogic.minutesLeftInBook(120_000, 1.7f))     // clamped
    }

    /** The counter works on raw XHTML bytes: markup must not be counted, text must be. */
    @Test fun words_are_counted_outside_tags_only() {
        val xhtml = """<?xml version="1.0"?><p class="lead">Hello brave   new world</p><span title="a b c">again</span>"""
        assertEquals(5, ReaderLogic.countWords(xhtml.toByteArray()))       // hello brave new world again
        assertEquals(0, ReaderLogic.countWords("<p></p>".toByteArray()))
        assertEquals(0, ReaderLogic.countWords(ByteArray(0)))
    }

    @Test fun punctuation_entities_and_multibyte_text_do_not_split_words() {
        assertEquals(3, ReaderLogic.countWords("Tom &amp; Jerry".toByteArray()))
        assertEquals(2, ReaderLogic.countWords("naïve café".toByteArray()))   // 2-byte chars stay one word
    }

    /** TTS input: sentences packed under the engine's per-utterance cap, nothing lost. */
    @Test fun tts_chunks_keep_every_word_and_stay_under_the_cap() {
        val text = (1..400).joinToString(" ") { "sentence number $it ends here." }
        val chunks = ReaderLogic.ttsChunks(text)
        assertTrue("expected more than one chunk", chunks.size > 1)
        assertTrue("a chunk is too long", chunks.all { it.length <= ReaderLogic.TTS_CHUNK })
        val joined = chunks.joinToString(" ")
        assertEquals(400, Regex("number").findAll(joined).count())
    }

    @Test fun one_monstrous_sentence_is_split_rather_than_dropped() {
        val text = "x".repeat(ReaderLogic.TTS_CHUNK * 2 + 5)
        val chunks = ReaderLogic.ttsChunks(text)
        assertTrue(chunks.all { it.length <= ReaderLogic.TTS_CHUNK })
        assertEquals(text.length, chunks.sumOf { it.length })
    }

    @Test fun an_empty_chapter_produces_no_speech() {
        assertTrue(ReaderLogic.ttsChunks("   \n  ").isEmpty())
    }

    /** Play from where the reader is: the offset lands just after a sentence, never mid-word. */
    @Test fun tts_starts_at_the_readers_position_snapped_to_a_sentence() {
        val text = "First sentence here. Second sentence here. Third sentence here."
        assertEquals(0, ReaderLogic.ttsStartOffset(text, 0f))
        val at = ReaderLogic.ttsStartOffset(text, 0.45f)          // inside the second sentence
        assertTrue("landed mid-word: ${text.substring(at)}", text.substring(at).startsWith("Third") ||
            text.substring(at).startsWith("Second"))
        assertEquals(0, ReaderLogic.ttsStartOffset("", 0.5f))
    }

    /** The Contents marker has to survive a TOC href and a locator href naming the same file differently. */
    @Test fun a_chapter_key_matches_a_toc_link_to_its_locator() {
        assertEquals(ReaderLogic.chapterKey("OEBPS/ch03.xhtml"), ReaderLogic.chapterKey("ch03.xhtml"))
        assertEquals(ReaderLogic.chapterKey("/OEBPS/text/ch03.xhtml#p12"), ReaderLogic.chapterKey("ch03.xhtml"))
        assertEquals("ch03.xhtml", ReaderLogic.chapterKey("ch03.xhtml"))
    }

    /** A key must not collapse 11.xhtml onto 1.xhtml: an endsWith comparison would. */
    @Test fun a_chapter_key_is_not_fooled_by_a_shared_suffix() {
        assertFalse(ReaderLogic.chapterKey("OEBPS/ch11.xhtml") == ReaderLogic.chapterKey("ch1.xhtml"))
        assertEquals("ch11.xhtml", ReaderLogic.chapterKey("ch11.xhtml#p2"))
    }

    @Test fun a_chapter_key_of_nothing_is_null() {
        assertNull(ReaderLogic.chapterKey(null))
        assertNull(ReaderLogic.chapterKey(""))
        assertNull(ReaderLogic.chapterKey("   "))
        assertEquals("ch1.xhtml", ReaderLogic.chapterKey("ch1.xhtml#"))
    }

    // --- chapterTitles -------------------------------------------------------------------------

    private fun link(href: String, title: String? = null, children: List<ReaderLogic.TocNode> = emptyList()) =
        ReaderLogic.TocNode(href, title, children)

    @Test fun toc_titles_are_keyed_by_full_href_and_last_segment() {
        val m = ReaderLogic.chapterTitles(listOf(link("OEBPS/ch01.xhtml", "One")), emptyList())
        assertEquals("One", m["OEBPS/ch01.xhtml"])
        assertEquals("One", m["ch01.xhtml"])
    }

    @Test fun children_are_walked_and_a_blank_title_is_absent() {
        val toc = listOf(link("a.xhtml", "A", listOf(link("b.xhtml", "B"), link("c.xhtml", " "))))
        val m = ReaderLogic.chapterTitles(toc, emptyList())
        assertEquals("B", m["b.xhtml"])
        assertNull(m["c.xhtml"])
        assertNull(ReaderLogic.chapterTitles(listOf(link("d.xhtml")), emptyList())["d.xhtml"])
    }

    @Test fun reading_order_fills_a_gap_but_never_overwrites_the_toc() {
        val toc = listOf(link("ch01.xhtml", "From the toc"))
        val order = listOf(link("ch01.xhtml", "From the spine"), link("ch02.xhtml", "Only in the spine"))
        val m = ReaderLogic.chapterTitles(toc, order)
        assertEquals("From the toc", m["ch01.xhtml"])
        assertEquals("Only in the spine", m["ch02.xhtml"])
    }

    // --- the save debounce ----------------------------------------------------------------------

    @Test fun a_first_locator_saves_at_once_and_a_quick_turn_waits() {
        // now is elapsedRealtime, so a zero lastSaved is a boot-time gap, not a fresh start at zero.
        assertEquals(0L, ReaderLogic.saveDelay(now = 1_000_000, lastSaved = 0))            // nothing saved yet
        assertEquals(800L, ReaderLogic.saveDelay(now = 1_000, lastSaved = 900))            // 100 ms ago
        assertEquals(800L, ReaderLogic.saveDelay(now = 1_004_999, lastSaved = 1_000_000))  // 1 ms short
        assertEquals(0L, ReaderLogic.saveDelay(now = 1_005_000, lastSaved = 1_000_000))    // exactly the floor
    }

    /**
     * The seek bar's one gesture bug, as arithmetic. Release used to fall straight back to bookProgress, which the
     * reader only writes when the next locator lands - so the knob went back to where the drag started and then
     * jumped to the target, once per drag.
     */
    @Test fun a_released_seek_keeps_its_value_until_the_reader_lands() {
        // Nothing touched: the bar follows the book.
        assertEquals(0.20f, ReaderLogic.seekValue(null, null, 0.20f), 0f)
        // A thumb on the bar wins over both.
        assertEquals(0.70f, ReaderLogic.seekValue(0.70f, 0.40f, 0.20f), 0f)
        // Let go, not landed: still 0.70, not back to 0.20.
        assertEquals(0.70f, ReaderLogic.seekValue(null, 0.70f, 0.20f), 0f)
        // Landed: progress takes over again.
        assertEquals(0.70f, ReaderLogic.seekValue(null, null, 0.70f), 0f)
    }

    @Test fun a_released_seek_is_held_only_while_progress_has_not_moved() {
        assertTrue(ReaderLogic.seekHeld(0.70f, base = 0.20f, progress = 0.20f))    // nothing landed yet
        assertFalse(ReaderLogic.seekHeld(0.70f, base = 0.20f, progress = 0.69f))   // the locator arrived
        assertFalse(ReaderLogic.seekHeld(null, base = 0.20f, progress = 0.20f))    // no seek in flight
        // Let go where the book already is: no locator will be written, so there is nothing to hold for.
        assertFalse(ReaderLogic.seekHeld(0.20f, base = 0.20f, progress = 0.20f))
    }

    @Test fun a_chapter_figure_only_describes_the_chapter_on_screen() {
        // Not showing a position: the figure is the chapter you are in.
        assertTrue(ReaderLogic.chapterFigureApplies(null, hereHref = "OEBPS/ch03.xhtml"))
        // The thumb is over this chapter, whatever shape the two hrefs arrive in.
        assertTrue(ReaderLogic.chapterFigureApplies("OEBPS/ch03.xhtml#p12", hereHref = "OEBPS/ch03.xhtml"))
        assertTrue(ReaderLogic.chapterFigureApplies("ch03.xhtml", hereHref = "OEBPS/ch03.xhtml"))
        // The thumb has been carried into another chapter: its words and progress are not the ones held.
        assertFalse(ReaderLogic.chapterFigureApplies("OEBPS/ch12.xhtml", hereHref = "OEBPS/ch03.xhtml"))
        // No chapter known yet - nothing to describe either.
        assertFalse(ReaderLogic.chapterFigureApplies("OEBPS/ch03.xhtml", hereHref = null))
    }
}
