package app.kairn.ui.theme

import app.kairn.data.Ambient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ambient wash is a perception rule, so it is pinned with numbers instead of an opinion: every choice must be
 * visible on a phone (the unslop pass buried it at a 4% wash and all seven read as the same flat neutral), it must
 * stay a tint under the panels rather than a second colour scheme, and no two choices may draw the same picture.
 *
 * Custom and Match are not recipes of their own - they are the same three-bloom shape with a hue the reader or the
 * cover supplies - so they are held to the same bounds by sweeping the wheel instead of by naming a colour.
 */
class AmbientWashTest {

    /** The hand-tuned recipes, which are the only ones that can collide with each other. */
    private val presets = listOf(
        Ambient.MINT, Ambient.OCEAN, Ambient.SUNSET, Ambient.ROSE, Ambient.VIOLET, Ambient.FOREST, Ambient.EMBER,
    )

    /** The strongest alpha the backdrop paints for one choice, before the base is composited under it. */
    private fun backdropPeak(a: Ambient) = Glass.wash(a).blooms.maxOf { it.second.alpha }

    private fun peak(w: Wash) = w.blooms.maxOf { it.second.alpha }

    private fun signature(w: Wash) =
        w.blooms.joinToString("|") { (f, c) -> "${f[0]},${f[1]},${f[2]},${c.value}" } +
            w.veilAxis.name + (w.veil?.let { (x, y) -> "${x.value},${y.value}" } ?: "")

    @Test fun plain_paints_nothing() {
        val w = Glass.wash(Ambient.PLAIN)
        assertNull(w.veil)
        assertTrue(w.blooms.isEmpty())
        assertTrue(washFor(Ambient.PLAIN, hue = 168, coverHue = 12).blooms.isEmpty())
    }

    @Test fun every_choice_draws_a_wash() {
        // Resolved, not raw: Custom and Match only have a colour once a hue arrives, so the check goes through
        // washFor rather than asserting on a fallback nobody would ever see.
        for (a in Ambient.entries.filter { it != Ambient.PLAIN }) {
            val w = washFor(a, hue = 197, coverHue = 12)
            assertTrue("$a has no veil", w.veil != null)
            assertTrue("$a draws fewer than three blooms", w.blooms.size >= 3)
        }
    }

    @Test fun the_wash_is_visible_but_stays_a_tint() {
        for (a in presets) {
            val p = backdropPeak(a)
            assertTrue("$a peaks at $p - too faint to see on a phone", p >= 0.12f)
            assertTrue("$a peaks at $p - a colour scheme, not a tint", p <= 0.28f)
        }
    }

    @Test fun no_two_choices_draw_the_same_wash() {
        val signatures = presets.map { a -> signature(Glass.wash(a)) }
        assertEquals("two washes share a recipe", signatures.size, signatures.toSet().size)
    }

    @Test fun strength_scales_the_recipe_without_moving_it() {
        val full = Glass.wash(Ambient.MINT)
        val half = Glass.wash(Ambient.MINT, 0.5f)
        assertEquals(full.blooms.size, half.blooms.size)
        assertTrue(half.veil != null && full.veil != null)
        half.veil!!.let { (hx, _) ->
            assertEquals((full.veil!!.first.alpha * 0.5f), hx.alpha, 0.01f)
        }
        full.blooms.forEachIndexed { i, (f, c) ->
            assertEquals(f[0], half.blooms[i].first[0], 0f)
            assertEquals((c.alpha * 0.5f), half.blooms[i].second.alpha, 0.01f)
        }
    }

    @Test fun the_swatch_shows_the_recipe_stronger_than_the_backdrop() {
        for (a in presets) {
            val swatch = Glass.wash(a, 2.4f / Glass.WASH)
            assertTrue(
                "$a's swatch is no stronger than its backdrop",
                swatch.blooms.first().second.alpha > backdropPeak(a),
            )
            // Louder than the backdrop, but not a flat colour: past ~0.75 a 46dp dot stops showing where its blooms
            // are, and Sunset and Ember - six degrees apart in hue - would become the same orange circle.
            assertTrue("$a's swatch has gone flat at the bloom", swatch.blooms.first().second.alpha <= 0.75f)
        }
    }

    @Test fun custom_takes_the_hue_it_is_given() {
        val red = Glass.hueWash(0f)
        val cyan = Glass.hueWash(190f)
        assertTrue("two hues drew the same wash", signature(red) != signature(cyan))
        // Same geometry, different colour: the shape is the app's, only the hue is the reader's.
        assertEquals(red.blooms.size, cyan.blooms.size)
        red.blooms.forEachIndexed { i, (f, _) -> assertEquals(cyan.blooms[i].first.toList(), f.toList()) }
    }

    @Test fun custom_stays_inside_the_same_bounds_as_the_presets() {
        for (deg in 0 until 360 step 15) {
            val p = peak(Glass.hueWash(deg.toFloat()))
            assertTrue("hue $deg peaks at $p - too faint", p >= 0.12f)
            assertTrue("hue $deg peaks at $p - louder than a preset", p <= 0.28f)
        }
    }

    @Test fun match_spends_the_cover_and_falls_back_to_the_stored_hue() {
        assertEquals(
            "with no cover, Match must paint exactly what Custom would",
            signature(washFor(Ambient.CUSTOM, hue = 0, coverHue = null, strength = 1f)),
            signature(washFor(Ambient.MATCH, hue = 0, coverHue = null, strength = 1f)),
        )
        assertEquals(
            "with a cover, Match must paint the cover's hue and not the stored one",
            signature(Glass.hueWash(212f)),
            signature(washFor(Ambient.MATCH, hue = 168, coverHue = 212)),
        )
    }

    @Test fun the_readers_strength_moves_the_whole_recipe() {
        val quiet = washFor(Ambient.OCEAN, strength = 0.35f)
        val normal = washFor(Ambient.OCEAN, strength = 1f)
        val flood = washFor(Ambient.OCEAN, strength = 1.6f)
        assertTrue("the slider does nothing", peak(quiet) < peak(normal))
        assertTrue("the slider does nothing the other way", peak(normal) < peak(flood))
        // Still a tint at the top of the slider: a 0.275 recipe at 1.6 lands near 0.35, well short of a flat sheet.
        assertTrue("flood washes the page out", peak(flood) <= 0.45f)
    }

    @Test fun hue_of_a_colour_reads_the_wheel_correctly() {
        // Mint and amber are the two hues the app draws most; a wrong conversion here would make Match pick a colour
        // the reader has never seen on their shelf.
        assertEquals("mint", 162, hueOf(0xFF7EE0C3.toInt()))
        assertEquals("amber", 37, hueOf(0xFFE8B45C.toInt()))
        assertEquals(0, hueOf(0xFFFFFFFF.toInt()))
    }
}
