package app.kairn.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import app.kairn.ui.theme.glassSurface

/**
 * The window's own content, captured so a sheet above it can show it blurred.
 *
 * Null everywhere outside the app shell - the reader is its own Activity holding a Readium WebView, and a
 * platform view drawn outside the Compose layer cannot be captured, so a reader sheet stays opaque by design.
 */
val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * 28dp and a trace of grain. The radius is about the size of the thing being hidden: small enough that a cover
 * under the sheet is still a shape, large enough that its title is not readable.
 *
 * No tint here - the sheet's own fill is the tint, so the blur stays one material and the fill stays one number.
 */
internal val frostStyle = HazeStyle(tints = emptyList(), blurRadius = 28.dp, noiseFactor = 0.05f)

/**
 * Whether a real backdrop blur can be drawn at all.
 *
 * Haze switches on the same thing: RenderEffect arrived in Android 12, and below it Haze can only paint a scrim -
 * a tint pretending to be a blur, which is worse than the opaque sheet it would replace. So an older phone keeps
 * today's glass exactly, and the frost is a thing Android 12+ gets.
 */
fun hazeFrostAvailable(): Boolean = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

/** Mark a box as the thing sheets are frosted against. One state, shared with every effect that reads it. */
fun Modifier.hazeBackdrop(state: HazeState): Modifier = hazeSource(state = state)

/**
 * A panel that shows the window behind it, blurred, then tinted and edged like every other surface.
 *
 * [glassSurface] is applied over the blur rather than under it: the blur is the material, the fill is how much of
 * it the reader is meant to see through, and the rim is what tells the eye there is an edge.
 */
@Composable
fun Modifier.frosted(haze: HazeState, shape: Shape, fill: Color, style: HazeStyle = frostStyle): Modifier = this
    .clip(shape)
    .hazeEffect(state = haze, style = style)
    .glassSurface(shape, fill = fill)

/**
 * The floating bar's frost, and the one place a style has to name a colour.
 *
 * A sheet covers the window, so Haze can draw the blurred capture straight into it. A plate smaller than the window
 * makes Haze scale a capture into a layer of its own, and that path asks the style what sits behind the blur -
 * without an answer it throws. Transparent is the honest one: the plate's own fill is the tint, and the bar is a
 * narrow strip, so it needs less radius than a sheet does or the shelf behind it turns to soup.
 */
internal val plateFrostStyle = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = emptyList(),
    blurRadius = 18.dp,
    noiseFactor = 0.04f,
)

/**
 * How much of the bottom of the window a floating bar is covering.
 *
 * The bar is an overlay now, not a row in a column, so a list's last item would end underneath it. Screens add this
 * to their own bottom padding instead of guessing at a constant, because the bar's height changes with the font
 * scale and the navigation-bar inset.
 */
val LocalBarInset = androidx.compose.runtime.compositionLocalOf { androidx.compose.ui.unit.Dp(0f) }

/**
 * How far the current tab's content has travelled: 0 at rest, 1 once anything has gone under the top edge.
 *
 * The strip that frosts the status bar lives in the shell, not in a screen: a haze effect cannot sample its
 * own source, so the strip has to be a sibling of the backdrop. Screens only report; the shell owns the fade.
 */
val LocalTopScrim = androidx.compose.runtime.compositionLocalOf { androidx.compose.runtime.mutableFloatStateOf(0f) }
