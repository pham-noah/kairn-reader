package app.kairn

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import app.kairn.ui.kit.LensedSheetHost
import app.kairn.ui.kit.lensAvailable
import app.kairn.ui.kit.lensOverride
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The lensed sheet is drawn in this window, not in a Dialog - that is the whole reason `BookDetailBody` was split
 * out of `BookDetailSheet`. A Dialog is its own window, and a shader inside one only ever sees itself, so the sheet
 * would bend nothing.
 *
 * What a JVM can hold the host to, without a GPU: the sheet's content lands in the same composition as the shelf,
 * it is absent while nothing is chosen, "Still" still draws it, and back closes it through the host instead of
 * tearing the screen down. Whether the glass looks like glass is the debug lab's job, on a real GPU.
 *
 * The long-press route into the sheet (cover -> actions sheet -> Details) goes through a `ModalBottomSheet`, which
 * does not lay out under Robolectric, so that path is covered on a device rather than here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class LensSheetUiTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun resetGate() { lensOverride = null }

    @Composable
    private fun host(sheetUp: Boolean, flow: Float = 1f, onDismiss: () -> Unit = {}) =
        LensedSheetHost(
            flow = flow,
            title = "About this book",
            onDismiss = onDismiss,
            sheet = if (sheetUp) ({ Text("body-shelf-stats") }) else null,
        ) {
            Column { Text("the-shelf-behind") }
        }

    @Test fun the_sheet_body_is_drawn_in_the_same_window_as_the_shelf() {
        compose.setContent { host(sheetUp = true) }
        compose.onNodeWithText("the-shelf-behind").assertIsDisplayed()
        // Both in one tree: a Dialog would have put the body in a window of its own, where the lens cannot see it.
        compose.onNodeWithText("body-shelf-stats").assertIsDisplayed()
        compose.onNodeWithText("About this book").assertIsDisplayed()
    }

    @Test fun nothing_is_drawn_while_no_book_is_chosen() {
        compose.setContent { host(sheetUp = false) }
        compose.onNodeWithText("the-shelf-behind").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("body-shelf-stats").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("About this book").fetchSemanticsNodes().isEmpty())
    }

    @Test fun the_still_setting_still_draws_the_sheet() {
        // "Still" zeroes the motion terms in the shader; it is not a switch that takes the sheet away.
        compose.setContent { host(sheetUp = true, flow = 0f) }
        compose.onNodeWithText("body-shelf-stats").assertIsDisplayed()
    }

    @Test fun back_closes_the_sheet_through_the_host() {
        var dismissed = false
        compose.setContent { host(sheetUp = true, onDismiss = { dismissed = true }) }
        compose.onNodeWithText("body-shelf-stats").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        // close() runs the 180ms fall before it reports, so the flag lands a few frames later.
        compose.waitUntil(2_000) { dismissed }
        assertTrue(dismissed)
    }

    @Test fun the_lens_is_gated_on_android_13() {
        lensOverride = null
        assertFalse("Robolectric says so in Build.FINGERPRINT: there is no shader here", lensAvailable())
        lensOverride = true
        assertTrue(lensAvailable())
        lensOverride = false
        assertFalse(lensAvailable())
    }
}
