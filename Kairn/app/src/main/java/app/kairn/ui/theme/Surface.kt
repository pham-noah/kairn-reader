package app.kairn.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kairn.data.Ambient

/**
 * Glass (default, DEC-5): translucent panels over an ambient colour wash behind the app - a fill one step up from
 * the page, and a single hairline. No specular sheen, no drop shadow: those two were the reason the app looked
 * like a stack of lit tiles, and on a dark theme the fill already tells you what is above what.
 * Compose has no backdrop blur - it can only blur a view's own content, not what is behind it - so Glass is
 * translucency and edge, without true background blur.
 */
enum class SurfaceStyle { Glass, Solid }

/** The style currently in force, provided once at the theme root from settings. */
val LocalSurfaceStyle = staticCompositionLocalOf { SurfaceStyle.Glass }

/** The ambient wash colour, provided once at the theme root from settings. */
val LocalAmbient = staticCompositionLocalOf { Ambient.MINT }

/**
 * The wash the shell is painting, already resolved from the choice, the custom hue and the open book's cover.
 * Separate from [LocalAmbient] because what the reader picked (a name in a row) and what that choice paints (a
 * recipe) are not the same thing once CUSTOM and MATCH exist.
 */
val LocalWash = staticCompositionLocalOf { Glass.wash(Ambient.MINT) }

/**
 * How much of that recipe reaches the backdrop: the reader's own slider, 0.35..1.6. Provided once at the theme
 * root; a preview that wants a fixed strength overrides it locally instead of asking for a special recipe.
 */
val LocalWashStrength = staticCompositionLocalOf { 1f }

/**
 * What a control is holding down right now, before it is stored. The reader's slide on the intensity rail and on
 * the hue rail has to reach the backdrop *while the thumb is down* - the saved value only moves on release, and a
 * slider whose subject does not answer it is a slider that appears broken. The theme root resolves it once and
 * provides the result through [LocalWashStrength] / [LocalWash], so a live drag costs one provider, not a
 * parameter threaded through every screen. Null means "nothing is being held".
 */
@Stable
class WashPreview {
    var strength: Float? by mutableStateOf(null)
    var hue: Int? by mutableStateOf(null)

    fun clear() { strength = null; hue = null }
}

/** Provided by [KairnTheme]; controls write into it, nothing else reads it directly. */
val LocalWashPreview = staticCompositionLocalOf { WashPreview() }

/**
 * One ambient recipe: [veil] is a two-colour cast across the whole backdrop in the direction of [veilAxis],
 * [blooms] are the radial gradients that give that backdrop a centre of gravity.
 */
data class Wash(
    val veil: Pair<Color, Color>?,
    val veilAxis: VeilAxis = VeilAxis.DIAGONAL,
    val blooms: List<Pair<FloatArray, Color>>,
)

/** Which way the veil runs: a diagonal dusk, a horizon from sky to ground, or a sea running in from one edge. */
enum class VeilAxis { DIAGONAL, VERTICAL, HORIZONTAL }

/**
 * Whether a touch may be answered with a tick. Lives here beside the other shell-wide facts the kit reads, so a
 * control deep in a row never has to be handed a flag to know whether it is allowed to buzz.
 */
val LocalHaptics = staticCompositionLocalOf { true }

/** True when the app is drawing the Glass style. Reads a CompositionLocal, so it needs a composable scope. */
val glass: Boolean @Composable get() = LocalSurfaceStyle.current == SurfaceStyle.Glass

/** Colour + geometry tokens for the glass surfaces. */
object Glass {
    /**
     * Panel fill. Deliberately a DARK translucent tint, not a white one: with no backdrop blur, a white tint over a
     * dark page reads as a hazy white box. At 62% the wash behind a panel was effectively gone and Glass read as a
     * slab; at 49% the ambient colour arrives through the panel and the rim has something to be an edge *of*.
     */
    val panelFill = Color(0x7D1E242B)     // ~49% of the dark surface colour, a step darker to hold the same weight
    val fill = Color(0x14FFFFFF)          // subtle fill for small controls (chips, buttons)
    val well = Color(0x42000000)          // rgba(0,0,0,.26) inset wells: fields, tracks
    val hairline = Color(0x14FFFFFF)      // very subtle edge (~8% white), close to the fill - never a bright outline

    /** How much of the wash's lead bloom is cast into a panel body. 7% tints the slab, 20% paints it. */
    const val cast = 0.07f

    /** An opaque sheet: Solid, the reader, and every phone below Android 12, where no backdrop blur exists. */
    val sheetSolid = Color(0xF21B2024)

    /** A frosted sheet's tint over the blur: enough to hold body text, thin enough that the shelf shows through. */
    val sheetFrost = Color(0xB31A1F25)


    /**
     * Seven washes and the off switch, each with a different centre of gravity — not the same four blobs
     * recoloured. Mint opens at the top-left, Ocean floods from the right edge, Sunset burns along the bottom,
     * Rose blooms just left of centre, Violet hangs in the top-right corner, Forest rises from the bottom-left
     * and Ember glows out of the bottom-right. The veil is the whole backdrop's cast; the blooms give it
     * direction, so two choices can be told apart from the far corner of the screen, not only by hue.
     */
    // Seven recipes, seven different ways the light falls. They used to be one shape — three corner blooms, a
    // diagonal veil — coloured seven ways, and on a 46dp dot three of the ten choices at the default hue were
    // indistinguishable. What separates them now is geometry first and colour second: a count, a radius, an axis,
    // and a symmetry each recipe owns.

    /** Wide morning light out of one corner, opening across the page. The softest, largest bloom of the seven. */
    private val mintWash = Wash(
        veil = Color(0x1E7EE0C3) to Color(0x0A8FD9C6),
        blooms = listOf(
            bloom(0.00f, 0.00f, 0.95f, Color(0x307EE0C3)),   // mint, the whole top-left quarter
            bloom(0.92f, 0.18f, 0.55f, Color(0x2680B5EA)),   // sky, right edge
            bloom(0.30f, 0.62f, 0.70f, Color(0x1E62C9D6)),   // teal, drifting to the middle
        ),
    )

    /** A horizon: three small blooms on one low line, no corner light at all. The only recipe with a band. */
    private val oceanWash = Wash(
        veil = Color(0x1A4F86C6) to Color(0x082E6FA8),
        veilAxis = VeilAxis.HORIZONTAL,
        blooms = listOf(
            bloom(0.16f, 0.80f, 0.46f, Color(0x4062C9D6)),   // cyan, the water line, left
            bloom(0.50f, 0.82f, 0.40f, Color(0x364F86C6)),   // blue, the water line, centre
            bloom(0.84f, 0.78f, 0.34f, Color(0x2C2E6FA8)),   // deep blue, the water line, right
        ),
    )

    /** The sun on the line: one tight disc low and centred, and the sky above it. The only tight bloom. */
    private val sunsetWash = Wash(
        veil = Color(0x16C3A6F0) to Color(0x24FF8A5C),
        veilAxis = VeilAxis.VERTICAL,
        blooms = listOf(
            bloom(0.50f, 0.80f, 0.30f, Color(0x4EFF8A5C)),   // the disc: small, low, dead centre
            bloom(0.50f, 0.05f, 0.90f, Color(0x22C3A6F0)),   // violet sky, wide and high
            bloom(0.96f, 0.48f, 0.30f, Color(0x1EE06A8A)),   // coral, right edge
        ),
    )

    /** Symmetry: one bloom centred, two mirrored either side. The only recipe with a centre of gravity. */
    private val roseWash = Wash(
        veil = Color(0x1AE68B9B) to Color(0x08C3A6F0),
        blooms = listOf(
            bloom(0.50f, 0.46f, 1.00f, Color(0x46E68B9B)),   // rose, the whole middle
            bloom(0.12f, 0.14f, 0.46f, Color(0x1CE68B9B)),   // mirrored
            bloom(0.88f, 0.86f, 0.46f, Color(0x1CE68B9B)),   // mirrored
        ),
    )

    /** Aurora: two very wide sweeps out of the top-right, brighter on the right than anywhere else. */
    private val violetWash = Wash(
        veil = Color(0x0C5B4FB0) to Color(0x20C3A6F0),
        veilAxis = VeilAxis.HORIZONTAL,
        blooms = listOf(
            bloom(1.00f, 0.00f, 1.10f, Color(0x3EC3A6F0)),   // violet, the widest bloom in the app
            bloom(0.55f, 0.34f, 0.85f, Color(0x22B39CF0)),   // the sweep across the middle
            bloom(0.10f, 0.86f, 0.45f, Color(0x1C4F86C6)),   // blue anchor, lower-left
        ),
    )

    /** Dappled: five small blooms scattered with no corner light. The only recipe without one big source. */
    private val forestWash = Wash(
        veil = Color(0x104FA57A) to Color(0x062F5A44),
        blooms = listOf(
            bloom(0.18f, 0.28f, 0.38f, Color(0x3E4FA57A)),   // moss, upper-left
            bloom(0.64f, 0.16f, 0.30f, Color(0x346FBF8F)),   // fern, upper-right
            bloom(0.40f, 0.60f, 0.34f, Color(0x304FA57A)),   // moss, middle
            bloom(0.84f, 0.58f, 0.30f, Color(0x2A6FBF8F)),   // fern, middle-right
            bloom(0.14f, 0.86f, 0.36f, Color(0x242F5A44)),   // pine, lower-left
        ),
    )

    /** Low fire: a tight corner fire, and one amber spark held high above it. The only recipe with a spark. */
    private val emberWash = Wash(
        veil = Color(0x14E8B45C) to Color(0x1CFF5A3C),
        veilAxis = VeilAxis.VERTICAL,
        blooms = listOf(
            bloom(1.00f, 1.00f, 0.72f, Color(0x48FF6B4A)),   // fire, gathered into the bottom-right corner
            bloom(0.62f, 0.88f, 0.42f, Color(0x2AFF8A5C)),   // the smear along the bottom
            bloom(0.20f, 0.10f, 0.18f, Color(0x30FFC27A)),   // the spark: the smallest bloom in the app
        ),
    )

    /** fractionX, fractionY, radius fraction of the SHORT side, colour. */
    private fun bloom(x: Float, y: Float, r: Float, c: Color) = floatArrayOf(x, y, r) to c

    /**
     * How much of the recipe reaches the backdrop. The unslop pass dropped this to 0.20 — a 4% wash — and on a
     * phone the choice disappeared: every wash read as the same flat neutral. At 0.80 the lead bloom lands near
     * 19%, visible at the edges and in the gaps between panels, still a tint under the panels rather than a
     * second colour scheme.
     */
    const val WASH = 0.80f

    /**
     * The recipe for a chosen wash, dimmed by [strength] without moving its blooms. PLAIN carries nothing, so the
     * base colour shows alone.
     *
     * The swatch in Settings passes a strength above 1 because it is 44dp across and has one job — telling the
     * washes apart; the surface preview does the same at ~1.4.
     */
    fun wash(ambient: Ambient, strength: Float = 1f): Wash = when (ambient) {
        Ambient.MINT -> mintWash
        Ambient.OCEAN -> oceanWash
        Ambient.SUNSET -> sunsetWash
        Ambient.ROSE -> roseWash
        Ambient.VIOLET -> violetWash
        Ambient.FOREST -> forestWash
        Ambient.EMBER -> emberWash
        // Resolved by [washFor] before it gets here - a name alone cannot say what colour CUSTOM or MATCH is. Mint
        // keeps the backdrop sane if one ever arrives unresolved.
        Ambient.CUSTOM, Ambient.MATCH -> mintWash
        Ambient.PLAIN -> Wash(null, blooms = emptyList())
    }.scaled(strength * WASH)

    /**
     * Any hue on the wheel, in the same three-bloom shape as the hand-tuned recipes. Nobody is going to hand-write
     * 360 recipes, and a reader who wants 197 degrees should not be told the wheel starts at mint; the lead bloom
     * takes the hue itself and the two supports sit 30 degrees either side, so it keeps the lit-from-one-corner
     * feel of the presets instead of becoming a flat tint.
     */
    fun hueWash(hueDeg: Float, strength: Float = 1f): Wash {
        val h = ((hueDeg % 360f) + 360f) % 360f
        fun c(dh: Float, sat: Float, a: Float) =
            Color.hsv((h + dh + 360f) % 360f, sat, 0.92f).copy(alpha = a)
        // Alphas match the presets at rest (veil 0x1E/0x0C, lead bloom 0x46), so Custom cannot be a louder wash
        // than the seven it sits beside.
        return Wash(
            veil = c(24f, 0.52f, 0.12f) to c(-18f, 0.48f, 0.05f),
            blooms = listOf(
                bloom(0.00f, 0.00f, 0.75f, c(0f, 0.62f, 0.275f)),
                bloom(1.00f, 0.15f, 0.60f, c(30f, 0.50f, 0.165f)),
                bloom(0.08f, 0.88f, 0.55f, c(-30f, 0.45f, 0.13f)),
            ),
        ).scaled(strength * WASH)
    }
}

/** Every alpha in the recipe multiplied by [k], so strength never moves a bloom - only how much of it lands. */
private fun Wash.scaled(k: Float): Wash {
    fun Color.dim() = copy(alpha = (alpha * k).coerceIn(0f, 1f))
    return Wash(
        veil = veil?.let { (a, b) -> a.dim() to b.dim() },
        veilAxis = veilAxis,
        blooms = blooms.map { (f, c) -> f to c.dim() },
    )
}

/**
 * What a choice actually paints: CUSTOM spends the reader's hue, MATCH spends the open book's cover hue and falls
 * back to that stored hue when there is no cover to read (an empty shelf, a broken file). Everything else is a
 * named recipe, unchanged.
 */
fun washFor(ambient: Ambient, hue: Int = 168, coverHue: Int? = null, strength: Float = 1f): Wash = when (ambient) {
    Ambient.CUSTOM -> Glass.hueWash(hue.toFloat(), strength)
    Ambient.MATCH -> Glass.hueWash((coverHue ?: hue).toFloat(), strength)
    else -> Glass.wash(ambient, strength)
}

/**
 * The hue of an ARGB colour in degrees. A grey returns 0, which is a red the reader never asked for - callers that
 * can tell grey from colour pass null instead.
 */
fun hueOf(argb: Int): Int {
    // Plain arithmetic, not android.graphics.Color.colorToHSV: this runs for every cover the shelf shows, and a
    // unit test on the plain JVM has no real android.graphics to call - the stub answers zero, which would paint
    // every Match wash red.
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val mx = maxOf(r, g, b)
    val d = mx - minOf(r, g, b)
    if (d == 0f) return 0
    val h = when (mx) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }
    return ((h.toInt() % 360) + 360) % 360
}

/**
 * How much of the recipe Solid keeps. Glass sits ON the wash (its panels are translucent, so the colour reaches
 * them); a Solid panel is opaque and only the gaps between cards show the backdrop, so the gaps carry the whole
 * recipe — at the same strength the wash would be hidden behind the very panels the mode is made of.
 */
const val SOLID_WASH = 1f / Glass.WASH

/**
 * Paints an ambient wash — veil first, then blooms — into this DrawScope. One implementation for the backdrop,
 * the Settings swatches and the surface previews, so a swatch can never keep drawing a recipe the app dropped.
 */
fun DrawScope.paintWash(wash: Wash) {
    wash.veil?.let { (a, b) ->
        val (start, end) = when (wash.veilAxis) {
            VeilAxis.DIAGONAL -> Offset.Zero to Offset(size.width, size.height)
            VeilAxis.VERTICAL -> Offset.Zero to Offset(0f, size.height)
            VeilAxis.HORIZONTAL -> Offset.Zero to Offset(size.width, 0f)
        }
        drawRect(Brush.linearGradient(listOf(a, b), start, end))
    }
    val minDim = minOf(size.width, size.height)
    wash.blooms.forEach { (f, color) ->
        drawRect(
            Brush.radialGradient(
                colors = listOf(color, Color.Transparent),
                center = Offset(f[0] * size.width, f[1] * size.height),
                radius = f[2] * minDim,
            ),
            // Screen, not src-over: ambient light adds to what is already on the glass, and adding keeps the base
            // neutral dark at the edges where a bloom has faded out instead of leaving a grey skirt behind.
            blendMode = BlendMode.Screen,
        )
    }
}

/**
 * Paints the ambient colour wash as the backdrop of this node. Uses drawWithCache so the veil and the blooms are
 * built once per size rather than per frame. Reads the ambient choice, so it must be called from a composable
 * scope.
 */
@Composable
fun Modifier.ambientWash(strength: Float = 1f): Modifier {
    // The recipe arrives resolved from the theme root; the multiplier here is only how much of it this node wants
    // (Solid needs more, a preview wants a readable amount) times what the reader asked for.
    val base = LocalWash.current
    val user = LocalWashStrength.current
    // The paper under the wash is the style's own: near-black for Solid, the glass base for Glass. The wash itself
    // is the same recipe either way - it is the one thing the two modes share - but Solid damps it: a mint bloom
    // at full strength over a near-black page is a green wall with black tiles on it, which is neither style.
    // Half strength keeps the tint as a ground note instead of letting it own the screen.
    val paper = if (glass) K.bg else Solid.bg
    val wet = strength * if (glass) 1f else 0.45f
    return this.drawWithCache {
        val wash = base.scaled(wet * user)
        onDrawWithContent {
            drawRect(paper)
            paintWash(wash)
            drawContent()
        }
    }
}

/**
 * The shared panel recipe: a translucent fill and a beveled rim — the edge, not the body.
 *
 * A white gradient across the top of every panel was once tried and removed, and it was the tell: every card, chip
 * and button on screen wearing a highlight. So the light lives in the 1dp edge only. The rim runs bright at the
 * top-left to dark at the bottom-right, the way a pane catches a light source above and behind the reader, and it
 * flips for a fill that is already light — a bright edge on a pale pill reads as a glow, a dark one as a cut.
 *
 * The body stays flat on purpose. On a dark theme the depth is the surface step and the edge, and a panel that
 * lights itself in the middle is the one thing that made Glass read as a photograph of glass rather than glass.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    fill: Color = Glass.panelFill,
    elevation: Dp = 0.dp,
    hairline: Color = Glass.hairline,
): Modifier {
    // The panel picks up the light it stands in: a cast of the wash's lead bloom, so a sunrise sits warm inside the
    // cards and a forest reads green. Real glass is coloured by what is behind it; with no backdrop blur this cast
    // is the only way a panel belongs to the wash instead of floating over it as a neutral grey slab.
    val cast = LocalWash.current.blooms.firstOrNull()?.second
        ?.copy(alpha = Glass.cast)
        ?: Color.Transparent
    return this
    .glassShadow(elevation, shape = shape)
    .clip(shape)
    .background(fill, shape)
    // Under the children, never over them: the cast tints the pane, not the words on it.
    .background(cast, shape)
    .drawWithCache {
        val r = (shape.createOutline(size, layoutDirection, this) as? Outline.Rounded)
            ?.roundRect?.topLeftCornerRadius?.x ?: 0f
        // Which side of the fill is lit: a dark pane catches a bright edge, a pale one is cut by a dark edge.
        val pale = fill.compositeOver(K.bg).luminance() > 0.32f
        val rim = Brush.linearGradient(
            colorStops = arrayOf(
                0f to if (pale) Color(0x24FFFFFF) else Color(0x59FFFFFF),
                0.55f to hairline,
                1f to if (pale) Color(0x24000000) else Color(0x3D000000),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        val width = 1.dp.toPx()
        onDrawWithContent {
            drawContent()
            // Half a pixel in, so the stroke's outer edge lands inside the clip instead of being cut by it.
            drawRoundRect(
                brush = rim,
                topLeft = Offset(width / 2f, width / 2f),
                size = Size(size.width - width, size.height - width),
                cornerRadius = CornerRadius(r - width / 2f, r - width / 2f),
                style = Stroke(width),
            )
        }
    }
}

/** A soft drop shadow in a SINGLE draw pass: a gradient brush built once per size (drawWithCache) and painted as one rect, so it allocates nothing per frame and adds no offscreen RenderNode. */
fun Modifier.glassShadow(elevation: Dp, color: Color = Color.Black, shape: Shape = RectangleShape): Modifier =
    if (elevation.value <= 0f) this else this.drawWithCache {
        val el = elevation.toPx()
        // Inset by (most of) the corner radius, so a pill or circle gets no square shadow corners past its curve.
        val r = (shape.createOutline(size, layoutDirection, this) as? Outline.Rounded)?.roundRect?.bottomLeftCornerRadius?.x ?: 0f
        val inset = (r * 0.6f).coerceAtMost(size.width / 2f)
        val brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = 0.34f), color.copy(alpha = 0.10f), Color.Transparent),
            startY = size.height,
            endY = size.height + el,
        )
        onDrawBehind {
            drawRect(
                brush = brush,
                topLeft = androidx.compose.ui.geometry.Offset(inset, size.height),
                size = Size(size.width - 2f * inset, el),
            )
        }
    }

/**
 * Solid: the same panel weight as Glass, arrived at the other way. An opaque fill with a vertical fall-off (the top
 * of a milled panel catches the light, the bottom turns away), a hairline that is brighter at the top edge than at
 * the bottom, and a tight shadow instead of a soft one. Flat grey plus a 1dp outline was the whole of Solid before,
 * and it read as a box drawn on the background rather than a surface with weight.
 */
fun solidTone(c: Color): Color = when (c) {
    K.bg -> Solid.bg
    K.surf -> Solid.surf
    K.surf2 -> Solid.surf2
    K.line -> Solid.line
    K.switchOff -> Solid.switchOff
    else -> c
}

fun Modifier.solidSurface(shape: Shape, fill: Color = K.surf, elevation: Dp = 4.dp): Modifier = this
    .glassShadow(elevation, shape = shape)
    .clip(shape)
    .background(
        Brush.verticalGradient(
            0f to lerp(solidTone(fill), Color.White, 0.055f),
            0.55f to solidTone(fill),
            1f to lerp(solidTone(fill), Color.Black, 0.03f),
        ),
        shape,
    )
    .border(
        1.dp,
        Brush.verticalGradient(
            0f to Color(0x26FFFFFF), 0.55f to solidTone(K.line), 1f to solidTone(K.line).copy(alpha = 0.55f),
        ),
        shape,
    )

/** The Solid well: darker than the panel and shadowed from the top, so it reads as cut into the card. */
fun Modifier.solidWell(shape: Shape): Modifier = this
    .clip(shape)
    .background(K.bg)
    .border(1.dp, Brush.verticalGradient(0f to Color(0x38000000), 1f to K.line), shape)

/** A well (inset) surface: fields, segmented tracks - darker than the panel, no shadow. */
fun Modifier.glassWell(shape: Shape): Modifier = this
    .clip(shape)
    .background(Glass.well, shape)
    .border(1.dp, Glass.hairline, shape)
