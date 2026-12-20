package app.kairn.ui.kit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** See `docs/adr/0001-motion.md`. */
object Motion {
    private const val TAU = 6.2831855f

    /** k = (2π/T)² for a spring that settles in [response] seconds at unit mass. */
    private fun <T> springIn(damping: Float, response: Float): SpringSpec<T> =
        spring(dampingRatio = damping, stiffness = (TAU / response).let { it * it })

    val chrome: FiniteAnimationSpec<Float> = springIn(1f, 0.40f)
    val chromeColor: FiniteAnimationSpec<androidx.compose.ui.graphics.Color> = springIn(1f, 0.40f)
    val sheet: FiniteAnimationSpec<Float> = springIn(0.8f, 0.30f)
    val release: FiniteAnimationSpec<Float> = springIn(0.7f, 0.25f)
    val settle: FiniteAnimationSpec<Float> = springIn(1f, 0.30f)
    val enter: FiniteAnimationSpec<Float> = springIn(1f, 0.35f)
    val enterInt: FiniteAnimationSpec<IntOffset> = springIn(1f, 0.35f)
    val pressDown: FiniteAnimationSpec<Float> = tween(durationMillis = 90, easing = LinearOutSlowInEasing)
    val tab: FiniteAnimationSpec<IntOffset> = tween(durationMillis = 120, easing = LinearOutSlowInEasing)
    val fade: FiniteAnimationSpec<Float> = tween(durationMillis = 90, easing = LinearOutSlowInEasing)
    val exitInt: FiniteAnimationSpec<IntOffset> = tween(durationMillis = 90, easing = LinearOutSlowInEasing)
    val dp: FiniteAnimationSpec<Dp> = springIn(1f, 0.25f)
    /** For animateContentSize: a paragraph or a row growing to its new height in place. */
    val size: FiniteAnimationSpec<IntSize> = springIn(1f, 0.30f)
}

/**
 * Press feedback: the surface sinks a little under the finger and comes back on release.
 *
 * 90 ms down, a damped spring up, 4% - enough that the tap feels answered, short enough that a fast double tap
 * never sees the second state. It scales rather than growing a shadow: a scale cannot move anything else on
 * screen, so the row a button sits in never reflows under the finger.
 *
 * The way back is a spring, not the same 90 ms played backwards: a press that returns at the speed it sank reads
 * as a checkbox, and it cannot be interrupted when the finger lands again mid-rebound.
 */
@Composable
fun Modifier.pressFeedback(interaction: MutableInteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) Motion.pressDown else Motion.release,
        label = "press",
    )
    return this.scale(scale)
}

/** See `docs/adr/0014-press-light.md`. */
@Composable
fun Modifier.pressLight(interaction: MutableInteractionSource, shape: Shape, strength: Float = 1f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        if (pressed) { sweep.snapTo(0f); sweep.animateTo(1f, tween(340, easing = LinearEasing)) } else sweep.snapTo(0f)
    }
    return this.drawWithCache {
        // Built once per size, not per frame: the band is a fixed gradient and the travel is a canvas translate.
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val band = Brush.linearGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = 0.20f * strength),
                1f to Color.Transparent,
            ),
            start = Offset.Zero,
            end = Offset(size.width * 0.6f, 0f),
        )
        val stroke = 1.dp.toPx()
        onDrawWithContent {
            drawContent()
            val v = sweep.value
            if (v <= 0f || v >= 1f) return@onDrawWithContent
            // Clipped to the sweep alone, not to the whole control: a clip out here would cut the drop shadow
            // the surface already drew under itself.
            clipPath(path) {
                withTransform({ translate(size.width * (v * 1.8f - 0.9f), 0f) }) { drawRect(band) }
            }
            // The rim catches the same light: half a pixel in, so the stroke sits inside the edge.
            drawPath(
                path,
                color = Color.White.copy(alpha = 0.14f * strength * (1f - v)),
                style = Stroke(stroke),
            )
        }
    }
}

/** See `docs/adr/0018-swap-icon.md`. */
@Composable
fun SwapIcon(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    AnimatedContent(
        targetState = icon,
        transitionSpec = {
            (fadeIn(Motion.fade) + scaleIn(Motion.fade, initialScale = 0.74f)) togetherWith
                (fadeOut(Motion.fade) + scaleOut(Motion.fade, targetScale = 0.74f)) using
                SizeTransform(clip = false)
        },
        label = "swapIcon",
        modifier = modifier,
    ) { glyph -> Icon(glyph, contentDescription, tint = tint, modifier = Modifier.size(size)) }
}

/**
 * A single pulse the moment [trigger] changes: the "it happened" for a control whose whole answer is its
 * own state flip (a chapter's bookmark being set).
 *
 * Grows 16% and comes home on the release spring a pressed button rebounds with - one pass, never a loop,
 * and the first composition never pulses because nothing has happened yet. A change of [page] (another
 * chapter, another book) only resets the memory: landing on a chapter that happens to already carry a
 * bookmark is not the reader pressing this button, and the icon must not beat on every turn.
 */
@Composable
fun Modifier.confirmPulse(trigger: Any?, page: Any? = null, scale: Float = 1.16f): Modifier {
    val pulse = remember { Animatable(1f) }
    var last by remember(page) { mutableStateOf(trigger) }
    LaunchedEffect(trigger, page) {
        if (last != trigger) {
            last = trigger
            pulse.snapTo(1f)
            pulse.animateTo(scale, Motion.release)
            pulse.animateTo(1f, Motion.settle)
        } else {
            pulse.snapTo(1f)      // a page change mid-pulse: come home rather than freeze part-way
        }
    }
    // Drawn, not layered: a DrawScope scale of the content is the same pixels as a graphics-layer scale
    // and it is a draw pass a test can read back - the layer API is a no-op under Robolectric's draw.
    return this.drawWithContent {
        scale(pulse.value, pulse.value) { this@drawWithContent.drawContent() }
    }
}
