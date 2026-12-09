package app.kairn.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The volume rocker, as arithmetic.
 *
 * The gate lived in the Activity as a three-part condition (`volumeKeys && nav != null && sheet == NONE`) and
 * had no test, so the one property worth protecting - a page turn must not fire while the search field or the
 * note editor has the keyboard - was only ever checked by typing on a phone. Both the press and the release go
 * through the same answer now, which is what stops a page turn from also changing the call volume.
 */
class ReaderVolumeKeyTest {

    private fun turn(up: Boolean = false, down: Boolean = false, enabled: Boolean = true, sheetOpen: Boolean = false) =
        ReaderLogic.volumeTurn(up, down, enabled, sheetOpen)

    @Test fun the_rocker_pages_back_and_forward() {
        assertEquals(ReaderLogic.VolumeTurn.BACK, turn(up = true))
        assertEquals(ReaderLogic.VolumeTurn.FORWARD, turn(down = true))
    }

    @Test fun switched_off_in_settings_it_does_nothing() {
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn(up = true, enabled = false))
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn(down = true, enabled = false))
    }

    @Test fun a_sheet_open_means_the_reader_is_typing() {
        // The search field and the note editor are in the reader's own window: a key pressed while typing a
        // note must reach the keyboard, not turn the page under it.
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn(up = true, sheetOpen = true))
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn(down = true, sheetOpen = true))
    }

    @Test fun any_other_key_is_left_to_the_platform_and_a_sheet_still_wins() {
        // Neither a volume key nor a sheet: nothing to take. And a sheet blocks the rocker even with the
        // setting on, which is the pair the Activity used to spell out by hand.
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn())
        assertEquals(ReaderLogic.VolumeTurn.NONE, turn(up = true, enabled = true, sheetOpen = true))
    }

    @Test fun both_keys_at_once_are_still_one_turn() {
        // A chord (an accessibility switch, a stuck rocker) cannot page twice: up wins, and it wins once.
        assertEquals(ReaderLogic.VolumeTurn.BACK, turn(up = true, down = true))
    }
}
