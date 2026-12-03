package app.kairn.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp

/**
 * Press feedback: the surface sinks a little under the finger and comes back on release.
 *
 * 90 ms down, 90 ms up, 4% - enough that the tap feels answered, short enough that a fast double tap never
 * sees the second state. It scales rather than growing a shadow: a scale cannot move anything else on screen,
 * so the row a button sits in never reflows under the finger.
 */
@Composable
fun Modifier.pressFeedback(interaction: MutableInteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing),
        label = "press",
    )
    return this.scale(scale)
}

/**
 * The light half of a press: what the surface does while it sinks.
 *
 * A band of light travels across the control once, and its rim lifts as it goes. `pressFeedback` already answers a
 * tap with movement; movement alone reads as a spring, and the panel it happened to has nothing to say about the
 * light in the room. One pass, 340 ms: a control that keeps glowing is a notification, not a button.
 *
 * It snaps back to zero on release instead of animating home - the return trip would be the same sweep drawn
 * backwards, which looks like the light changing its mind.
 *
 * [strength] is for surfaces that are already the brightest thing on screen: the accent primary gets 0.6, not 1, or
 * the sweep washes it out at the exact moment the reader is looking at it.
 */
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
