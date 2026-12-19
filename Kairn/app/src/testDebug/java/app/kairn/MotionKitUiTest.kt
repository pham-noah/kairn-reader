package app.kairn

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.kairn.ui.kit.SwapIcon
import app.kairn.ui.kit.confirmPulse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The two motion primitives the reel's pass added: an icon that changes by crossing its old and new
 * glyphs, and a single pulse after a state flip. Both are timing, so the clock is stopped and stepped
 * a frame at a time - run to idle, a crossfade is indistinguishable from a hard swap, and a pulse is
 * over before any assertion can see it.
 *
 * The pulse is measured on the drawn pixels, not on bounds: a scale moves the glyph, not the layout,
 * so the bounds API answers the same 48dp at every moment of the animation. The square stays smaller
 * than the box it sits in because a draw is clipped to its layout bounds - the same reason the real
 * use (a 20dp glyph in a 48dp button) fits while it grows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionKitUiTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun an_icon_swap_crosses_its_two_glyphs_instead_of_hard_swapping() {
        var bookmarked by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SwapIcon(
                if (bookmarked) Icons.Default.BookmarkRemove else Icons.Default.BookmarkAdd,
                if (bookmarked) "Remove bookmark" else "Bookmark this chapter",
                Color.White,
            )
        }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(0, newGlyphs())

        bookmarked = true
        var mostGlyphs = 0
        for (frame in 1..30) {
            compose.mainClock.advanceTimeByFrame()
            mostGlyphs = maxOf(mostGlyphs, newGlyphs())
        }
        // A hard swap draws one icon on every frame. The crossfade draws the outgoing and the incoming
        // glyph together in the same box while they pass each other.
        assertEquals("both glyphs are on screen mid crossfade", 2, mostGlyphs)
        assertEquals("after the fade only the new glyph is left", 1, newGlyphs())
    }

    @Test fun a_confirm_pulse_grows_the_control_and_comes_home() {
        var tick by mutableStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                Modifier.testTag("pulse").confirmPulse(tick).size(48.dp),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(20.dp).background(Color.Red)) }
        }
        compose.mainClock.advanceTimeByFrame()
        val rest = redWidth()
        assertTrue("the box drew at rest: $rest px", rest > 0)

        tick++
        var peak = rest
        for (frame in 1..150) {                      // 2.5s: past both springs the pulse is made of
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithTag("pulse").fetchSemanticsNode()
            peak = maxOf(peak, redWidth())
        }
        assertTrue("the pulse grows the control: $rest px -> $peak px", peak > rest)
        assertEquals("the pulse comes home", rest, redWidth())
    }

    @Test fun a_confirm_pulse_ignores_the_first_composition() {
        var tick by mutableStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                Modifier.testTag("pulse").confirmPulse(tick).size(48.dp),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(20.dp).background(Color.Red)) }
        }
        compose.mainClock.advanceTimeByFrame()
        val rest = redWidth()
        for (frame in 1..60) {
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithTag("pulse").fetchSemanticsNode()
            assertEquals("nothing has happened yet, so nothing moves", rest, redWidth())
        }
    }

    private fun newGlyphs(): Int =
        compose.onAllNodesWithContentDescription("Remove bookmark").fetchSemanticsNodes().size

    /** How many px wide the red square is actually drawn. */
    private fun redWidth(): Int {
        val v = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        var first = -1
        var last = -1
        for (x in 0 until bmp.width) {
            var hit = false
            for (y in 0 until bmp.height step 4) {
                val p = bmp.getPixel(x, y)
                if (android.graphics.Color.red(p) > 200 && android.graphics.Color.green(p) < 60) { hit = true; break }
            }
            if (hit) { if (first < 0) first = x; last = x }
        }
        return if (first < 0) 0 else last - first + 1
    }
}
