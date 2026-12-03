package app.kairn

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.center
import androidx.compose.ui.test.up
import androidx.compose.ui.test.centerY
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.kairn.data.Ambient
import app.kairn.ui.kit.Tab
import app.kairn.ui.nav.tabSwipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import app.kairn.data.Book
import app.kairn.data.Store
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.kairn.ui.screens.AddBooksScreen
import app.kairn.ui.screens.LibraryScreen
import app.kairn.ui.screens.SettingsScreen
import app.kairn.ui.theme.KairnTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

/** The two screens a reader touches before there is a book open, drawn for real on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ScreensUiTest {

    @get:Rule val compose = createComposeRule()

    private fun store(): Store {
        val st = Store.forTesting(Files.createTempDirectory("kairn-ui2").toFile())
        runBlocking { st.load() }
        return st
    }

    @Test fun settings_draws_its_groups_and_controls() {
        val st = store()
        compose.setContent {
            KairnTheme {
                SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {})
            }
        }
        compose.waitForIdle()
        compose.onRoot().assertExists()
        assertTrue(compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().size > 0)
    }

    /**
     * The custom hue rail is a scrubber, not a tap: the thumb has to follow the finger for as long as the finger
     * is down. It moved to where the finger landed and then sat there, because the gesture never claimed the
     * pointer and the screen's vertical scroll took every move after the touch slop.
     */
    @Test fun the_custom_hue_rail_follows_the_finger_while_it_is_down() {
        val st = store()
        st.saveSettings { it.copy(ambient = Ambient.CUSTOM, washHue = 10) }
        compose.setContent {
            KairnTheme { SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {}) }
        }
        compose.waitForIdle()

        val rail = compose.onNodeWithContentDescription("Hue")
        rail.performScrollTo()
        rail.performTouchInput {
            down(Offset(2f, centerY))
            moveTo(Offset(width * 0.25f, centerY))
        }
        compose.waitForIdle()
        val quarter = rail.stateDescription()
        rail.performTouchInput { moveTo(Offset(width * 0.80f, centerY)) }
        compose.waitForIdle()
        val nearEnd = rail.stateDescription()
        rail.performTouchInput { up() }
        compose.waitForIdle()

        assertNotEquals("the thumb sat still while the finger moved", quarter, nearEnd)
        assertTrue("a scrub to 80% of the rail read $nearEnd", nearEnd.removeSuffix("\u00B0").toInt() > 220)
    }

    /**
     * A thumb does not travel in a perfect horizontal line. On a page that scrolls, a scrub that drifts a few dp
     * downwards used to be claimed by the scroll: the hue stopped following the finger and the page moved instead.
     * A control that owns a drag consumes it.
     */
    @Test fun scrubbing_the_hue_rail_never_scrolls_the_page() {
        val st = store()
        st.saveSettings { it.copy(ambient = Ambient.CUSTOM, washHue = 10) }
        compose.setContent {
            KairnTheme { SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {}) }
        }
        compose.waitForIdle()

        val rail = compose.onNodeWithContentDescription("Hue")
        rail.performScrollTo()
        val before = rail.getBoundsInRoot().top.value
        rail.performTouchInput {
            down(Offset(2f, centerY))
            moveTo(Offset(width * 0.25f, centerY + 6f))
            moveTo(Offset(width * 0.50f, centerY + 14f))
            moveTo(Offset(width * 0.80f, centerY + 22f))
        }
        compose.waitForIdle()
        val nearEnd = rail.stateDescription()
        rail.performTouchInput { up() }
        compose.waitForIdle()

        assertTrue("a drifting scrub to 80% read $nearEnd", nearEnd.removeSuffix("\u00B0").toInt() > 220)
        assertTrue(
            "the page scrolled under the scrub: $before -> ${rail.getBoundsInRoot().top.value}",
            kotlin.math.abs(before - rail.getBoundsInRoot().top.value) < 1f,
        )
    }

    /**
     * The settings tab is inside the shell's horizontal swipe, and the hue rail is a horizontal drag: without
     * claiming its own pointer, the rail lost the gesture to the tab swipe, the screen animated away under the
     * finger and the hue stopped where the swipe began.
     */
    @Test fun scrubbing_the_hue_rail_does_not_turn_the_tab() {
        val st = store()
        st.saveSettings { it.copy(ambient = Ambient.CUSTOM, washHue = 10) }
        var tab by mutableStateOf(Tab.Settings)
        compose.setContent {
            KairnTheme {
                Column(Modifier.fillMaxSize().then(Modifier.tabSwipe(tab) { tab = it })) {
                    SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {})
                }
            }
        }
        compose.waitForIdle()

        val rail = compose.onNodeWithContentDescription("Hue")
        rail.performScrollTo()
        rail.performTouchInput {
            down(Offset(2f, centerY))
            moveTo(Offset(width * 0.4f, centerY))
            moveTo(Offset(width * 0.85f, centerY))
        }
        compose.waitForIdle()
        val nearEnd = rail.stateDescription()
        rail.performTouchInput { up() }
        compose.waitForIdle()

        assertEquals("the scrub turned the tab instead of the hue", Tab.Settings, tab)
        assertTrue("the scrub to 85% read $nearEnd", nearEnd.removeSuffix("\u00B0").toInt() > 240)
    }

    /**
     * The intensity slider is answered by the backdrop it is describing. Reading only the saved value meant the
     * wash sat still until the thumb was let go - the one control whose whole job is "louder or quieter" gave no
     * answer while it was being moved.
     */
    @Test fun the_intensity_slider_moves_the_wash_while_the_thumb_is_down() {
        val st = store()
        st.saveSettings { it.copy(ambient = Ambient.MINT, washStrength = 0.5f) }
        var live = -1f
        compose.setContent {
            KairnTheme(washStrength = 0.5f) {
                live = app.kairn.ui.theme.LocalWashStrength.current
                SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {})
            }
        }
        compose.waitForIdle()
        assertEquals("the backdrop starts at the stored strength", 0.5f, live, 0.01f)

        val slider = compose.onNodeWithContentDescription("Intensity")
        slider.performScrollTo()
        slider.performTouchInput { down(center); moveTo(Offset(width - 2f, centerY)) }
        compose.waitForIdle()
        val during = live
        slider.performTouchInput { up() }
        compose.waitForIdle()

        assertTrue("the wash did not move while the thumb was down (still $during)", during > 1.2f)
    }

    private fun SemanticsNodeInteraction.stateDescription(): String =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    @Test fun add_books_draws_the_transfer_and_folder_options() {
        val st = store()
        compose.setContent {
            KairnTheme {
                AddBooksScreen(st, onBack = {}, onPickFolder = {}, onPickBook = {}, onImportFile = { _, _ -> })
            }
        }
        compose.waitForIdle()
        compose.onRoot().assertExists()
        assertTrue(compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().size > 0)
    }

    @Test fun the_reading_speed_control_shows_the_stored_value() {
        val st = store()
        st.saveSettings { it.copy(readingWpm = 300) }
        compose.setContent {
            KairnTheme { SettingsScreen(st, onWatchedFolders = {}, onBackup = {}, onScan = {}) }
        }
        compose.waitForIdle()
        // The control is a slider now, and the number it writes is the number it shows: 300 reads as "300 wpm"
        // rather than as the word "Fast", which told nobody what it was going to save.
        compose.onNodeWithText("Reading speed").assertExists()
        compose.onNodeWithText("300 wpm").assertExists()
    }

    /**
     * The tab host disposes a tab when another one is up, and that used to take the search with it: type a
     * query, glance at Notes, come back, and the box was empty and the grid back at the top. The state is
     * saved per tab now, so the query survives the round trip.
     */
    @Test fun the_library_keeps_its_search_while_another_tab_is_up() {
        val st = store()
        // One book, so the screen draws its grid (and the header's search) instead of the empty-library state.
        st.put(Book("b1", "Silver", "", "file:///silver.epub"))
        compose.setContent {
            KairnTheme {
                var library by remember { mutableStateOf(true) }
                val keep = rememberSaveableStateHolder()
                Column(Modifier.fillMaxSize()) {
                    TextButton({ library = !library }) { Text("swap") }
                    Box(Modifier.fillMaxSize()) {
                        if (library) {
                            keep.SaveableStateProvider("library") {
                                LibraryScreen(st, null, {}, {}, {}, {}, {})
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Search library").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("silver")
        compose.onNodeWithText("silver").assertExists()

        compose.onNodeWithText("swap").performClick()      // the tab leaves the composition
        compose.onNodeWithText("swap").performClick()      // and comes back
        compose.waitForIdle()

        assertTrue(
            "the query was lost when the tab was disposed",
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
                && runCatching { compose.onNodeWithText("silver").assertExists() }.isSuccess,
        )
    }
}
