package app.kairn.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The tap bands, as arithmetic.
 *
 * A tap on the page was decided inside the reader's Readium input listener, written out twice - once for the
 * scroll-mode branch and once for the paging branch - with the RTL mirror spelled out in both. Nothing tested
 * it: the bands were exercised by ReaderTapZoneTest on a device, which is where a broken split is expensive to
 * find and where the case "chapter too short to scroll" was never drawn at all. These are the same numbers the
 * listener now reads.
 */
class ReaderTapZoneLogicTest {

    // A 1080px-wide window: the edge bands end at 324px and begin again at 756px.
    private val w = 1080f

    private fun tap(x: Float, rtl: Boolean = false, scrolling: Boolean = false, canScroll: Boolean = false) =
        ReaderLogic.tapAction(x, w, rtl, scrolling, canScroll)

    @Test fun the_left_edge_pages_back_and_the_right_edge_pages_forward() {
        assertEquals(ReaderLogic.TapAction.BACK, tap(0f))
        assertEquals(ReaderLogic.TapAction.BACK, tap(323f))
        assertEquals(ReaderLogic.TapAction.FORWARD, tap(757f))
        assertEquals(ReaderLogic.TapAction.FORWARD, tap(w))
    }

    @Test fun the_middle_is_the_chrome() {
        assertEquals(ReaderLogic.TapAction.CHROME, tap(w / 2))
        assertEquals(ReaderLogic.TapAction.CHROME, tap(325f))
        assertEquals(ReaderLogic.TapAction.CHROME, tap(750f))
    }

    @Test fun a_tap_exactly_on_the_split_belongs_to_the_middle() {
        // The rule is strict on both sides: a band that starts at 30% must not also own the 30% point, or the
        // two zones share an x and which one wins is the order of the branches.
        assertEquals(ReaderLogic.TapAction.CHROME, tap(w * ReaderLogic.TAP_EDGE))
        assertEquals(ReaderLogic.TapAction.CHROME, tap(w * ReaderLogic.TAP_END))
    }

    @Test fun in_a_right_to_left_book_the_edges_mirror() {
        assertEquals(ReaderLogic.TapAction.FORWARD, tap(100f, rtl = true))
        assertEquals(ReaderLogic.TapAction.BACK, tap(1000f, rtl = true))
        assertEquals(ReaderLogic.TapAction.CHROME, tap(w / 2, rtl = true))
    }

    @Test fun a_chapter_that_scrolls_takes_no_edge_taps() {
        // A page turn in a scrolling chapter would jump the reader out of the chapter under the thumb.
        for (x in listOf(0f, 10f, w / 2, w - 10f, w)) {
            assertEquals("x=$x", ReaderLogic.TapAction.CHROME, tap(x, scrolling = true, canScroll = true))
        }
    }

    @Test fun a_chapter_too_short_to_scroll_keeps_its_edges() {
        // Nothing scrolls, so the edges are the only way out of it: a tap that can only raise the bars is a
        // dead page, and the two modes must agree on where the edges are.
        assertEquals(ReaderLogic.TapAction.BACK, tap(10f, scrolling = true, canScroll = false))
        assertEquals(ReaderLogic.TapAction.FORWARD, tap(w - 10f, scrolling = true, canScroll = false))
        assertEquals(ReaderLogic.TapAction.CHROME, tap(w / 2, scrolling = true, canScroll = false))
        for (x in listOf(120f, 400f, 900f)) {
            assertEquals("x=$x", tap(x), tap(x, scrolling = true, canScroll = false))
        }
    }

    @Test fun a_window_with_no_width_yet_is_the_chrome() {
        // The first tap can land before the container has been laid out; no division, no crash, no page turn.
        assertEquals(ReaderLogic.TapAction.CHROME, ReaderLogic.tapAction(10f, 0f, false, false, false))
        assertEquals(ReaderLogic.TapAction.CHROME, ReaderLogic.tapAction(0f, -1f, true, true, false))
    }
}
