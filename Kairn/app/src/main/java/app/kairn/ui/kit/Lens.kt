package app.kairn.ui.kit

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.foundation.gestures.detectTapGestures
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.Glass
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import androidx.activity.compose.BackHandler
import androidx.annotation.VisibleForTesting
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The lens: a sheet that bends what is behind it instead of blurring it.
 *
 * This is Android's own RuntimeShader (AGSL), not a blur library. Nothing is averaged, so no pixel loses its
 * identity: the shelf under the glass is displaced, strongest at the sheet's edge, and the sheet's tint sits on
 * the bent image. That is what makes it read as a sheet of glass rather than as a frosted panel.
 *
 * Three things about the platform, learned the hard way in the debug lab (`GlassLabActivity`):
 *
 * 1. A RuntimeShader's uniforms are read when the RenderEffect is CONSTRUCTED, not when it draws. Build the
 *    effect once and the lens freezes at the uniforms of that first build - all zeros, which is a lens with no
 *    size, which passes every pixel through untouched. No exception, no log, just glass that is not there. So
 *    the effect is rebuilt inside [androidx.compose.ui.graphics.GraphicsLayerScope] every frame below.
 * 2. `refract` is an SkSL builtin: a uniform cannot be called that, so the pull is `bend`.
 * 3. A RenderEffect can only sample the layer it is applied to. A ModalBottomSheet is a Dialog - its own window
 *    - so no shader in it can see the app behind it. That is why the sheet here is drawn in the app's window,
 *    as a sibling of the content on a full-screen Box, with the content's layer carrying the effect.
 *
 * Below API 33 there is no AGSL, so the whole thing reports unavailable and the caller keeps its dialog sheet.
 */
@VisibleForTesting
internal var lensOverride: Boolean? = null

fun lensAvailable(): Boolean = lensOverride ?: (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        // Robolectric has no GPU to compile a shader on, and its Build.FINGERPRINT says so.
        !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    )

/**
 * Whether a lensed sheet is up right now.
 *
 * The shell draws the tab bar under the screen; a sheet that covers the window would leave that bar as a strip
 * of the old screen peeking out below it, so the shell reads this and stands the bar down while a sheet is up -
 * which is what the dialog sheets did for free, by covering it.
 */
val LocalLensSheetOpen = staticCompositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

/**
 * The lens in AGSL, in the same algebra the film was tuned with.
 *
 * `bevel` is the band width (40 px of falloff), `bend` how far the image is pulled toward the edge normal,
 * `wave` the ripple that runs around the rim while the sheet moves, and `motion` the whole-body lag: the sheet
 * catches up with its own displacement a beat late, which is the part that reads as liquid. `liquid = 0` is the
 * same lens standing still - plain refraction, no lag, no ripple - which is the reader's setting.
 */
private const val LENS_AGSL = """
uniform shader content;
uniform float2 center;
uniform float2 halfSize;
uniform float2 motion;
uniform float corner;
uniform float liquid;
uniform float bend;
uniform float time;
uniform float3 tint;
uniform float tintAlpha;
uniform float blur;
uniform float glint;
uniform float lowQ;

float boxSdf(float2 p) {
    float2 d = abs(p - center) - (halfSize - corner);
    return length(max(d, float2(0.0))) + min(max(d.x, d.y), 0.0) - corner;
}

half4 main(float2 p) {
    float d = boxSdf(p);
    if (d > 0.0) return content.eval(p);
    float e = 0.75;
    float2 g = float2(boxSdf(p + float2(e, 0.0)) - boxSdf(p - float2(e, 0.0)),
                      boxSdf(p + float2(0.0, e)) - boxSdf(p - float2(0.0, e)));
    float2 n = length(g) > 0.0001 ? normalize(g) : float2(0.0, -1.0);
    float2 tang = float2(-n.y, n.x);
    float bevel = exp(-(-d) / 55.0);
    float wave = sin(atan(n.y, n.x) * 5.0 + time * 6.2832) * 5.0 * bevel * liquid;
    float2 off = n * (24.0 * bend * bevel) + tang * wave + motion * liquid * (0.55 + 0.45 * bevel);
    // The bend alone leaves the covers legible through the pane, and body text then fights them for contrast.
    // Two rings of taps over the bent image is the iOS recipe - refract, then take the detail out of it. One
    // ring alone bands into visible blobs where the taps land, so the inner ring halves the gap between them.
    // Every channel goes through the blur: keeping red and blue on single offset taps left white lettering
    // sharp, because white is sharp in all three channels at once.
    half4 sum = content.eval(p + off);
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7853982;
        float2 dir = float2(cos(a), sin(a));
        sum += content.eval(p + off + dir * blur);
        // The inner ring is the first thing dropped when the device cannot hold the frame. Nine taps read a
        // shade softer than seventeen and still do not band, which is what a single ring at this radius does.
        if (lowQ < 0.5) sum += content.eval(p + off + dir * blur * 0.5);
    }
    float taps = lowQ > 0.5 ? 9.0 : 17.0;
    float3 avg = float3((sum / taps).rgb);
    // The tint is what keeps body text legible, so it cannot be one number for every book: a white cover under
    // 0.66 of dark glass still fights the text, and a black one turns the pane into a hole. The blurred
    // backdrop's own luminance decides - bright backdrop, more tint; dark, less - and it costs nothing,
    // because the average is already in hand.
    float lum = dot(avg, float3(0.299, 0.587, 0.114));
    float alpha = clamp(tintAlpha + clamp((lum - 0.32) * 0.85, -0.10, 0.16), 0.45, 0.86);
    half4 bent = half4(mix(half3(avg), half3(tint), half(alpha)), 1.0);
    // Glass thick enough to bend also splits the light: inside the rim band the red and blue channels are taken
    // a little apart, so an edge carries a warm side and a cool one. Kept strictly to the band - the body keeps
    // the full-colour tap, which is what keeps white lettering crisp.
    float edgeBand = smoothstep(0.80, 1.0, bevel);
    if (edgeBand > 0.01) {
        // Two pixels at 3x, and only in the outer band: wider splits turn the ghosted text into red-and-blue
        // double vision, which reads as a rendering fault rather than as glass.
        float2 dOff = tang * (2.0 * edgeBand);
        half r = content.eval(p + off + dOff).r;
        half b = content.eval(p + off - dOff).b;
        bent.rgb = mix(bent.rgb, half3(r, bent.rgb.g, b), half(edgeBand * 0.45));
    }
    // A glass edge catches the light. Without this the tint simply stops at the rim, and the sheet reads as a
    // dark rectangle laid on the page instead of a pane with a thickness. Strongest where the rim faces up, and
    // stronger still on the edge the pane is travelling into - a pane thrown downward lights its bottom lip,
    // which is what makes the light look like it is coming off the room rather than off a fixed sun.
    float rim = exp(d / 3.0);
    float mvLen = length(motion);
    float2 mvDir = mvLen > 0.001 ? motion / mvLen : float2(0.0, -1.0);
    float lead = max(dot(n, mvDir), 0.0) * clamp(mvLen / 24.0, 0.0, 1.0);
    // `glint` is the settle: a damped flash that runs for ~200ms after the pane stops moving, so it reads as
    // having landed rather than simply stopped.
    float face = (0.55 + 0.45 * clamp(-n.y, 0.0, 1.0) + 0.55 * liquid * lead) * (1.0 + 0.9 * glint);
    bent.rgb = mix(bent.rgb, half3(1.0), half(0.30 * rim * face));
    // A tighter core on the very edge: without it the sheen fades out and the pane loses its thickness again.
    bent.rgb += half3(0.09) * half(rim * rim * face);
    return bent;
}
"""

/** The sheet's own tint over the bent backdrop. The same dark glass the sheets have always worn. */
private val lensTint = Color(0xFF1B2024)
/** How much of the tint covers the bent image: enough for body text, thin enough to see the bend. */
private const val LENS_TINT_ALPHA = 0.66f

/** AGSL is API 33; every caller checks the SDK before it gets here. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun newLensShader(): RuntimeShader = RuntimeShader(LENS_AGSL)

/**
 * Uploads this frame's uniforms and rebuilds the effect. A RenderEffect reads its uniforms when it is built,
 * so this has to run per frame: a remembered effect keeps the rect the sheet had on the first frame.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun lensEffect(
    shader: RuntimeShader, r: Rect, cornerPx: Float, blurPx: Float,
    motion: Offset, flow: Float, timeSec: Float, glint: Float, lowQ: Boolean,
): androidx.compose.ui.graphics.RenderEffect {
    // The sheet's bottom edge is the screen's edge: extend the box past it so its lower corners are never
    // drawn as two notches at the bottom of the phone.
    shader.setFloatUniform("center", r.center.x, r.center.y + cornerPx)
    shader.setFloatUniform("halfSize", r.width / 2f, r.height / 2f + cornerPx)
    shader.setFloatUniform("corner", cornerPx)
    shader.setFloatUniform("motion", motion.x, motion.y)
    shader.setFloatUniform("liquid", flow.coerceIn(0f, 1f))
    shader.setFloatUniform("bend", 1f)
    shader.setFloatUniform("time", timeSec)
    shader.setFloatUniform("tint", lensTint.red, lensTint.green, lensTint.blue)
    shader.setFloatUniform("tintAlpha", LENS_TINT_ALPHA)
    shader.setFloatUniform("blur", blurPx)
    shader.setFloatUniform("glint", glint)
    shader.setFloatUniform("lowQ", if (lowQ) 1f else 0f)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

/** The rim band and the pull, in pixels of the layer. 30dp of corner keeps the sheet's own geometry. */
private const val LENS_CORNER_DP = 30f

/**
 * The screen's content, with a sheet that bends it.
 *
 * [sheet] is the sheet's body or null when it is closed; [content] is the screen behind it, drawn exactly once,
 * inside the layer that carries the effect. The sheet's chrome (grabber, title, padding) is drawn here so every
 * sheet that opts into the lens looks like the ones that did not.
 *
 * Nothing renders the lens when the sheet is closed or when the device has no AGSL. [flow] only scales the
 * moving terms - at 0 the lens still bends the backdrop, it just stands still, which is the reader's choice.
 */
@Composable
fun LensedSheetHost(
    flow: Float = 1f,
    sheet: (@Composable ColumnScope.() -> Unit)?,
    onDismiss: () -> Unit,
    title: String? = null,
    /** One dim line under the title: the author, so two editions of one book are not the same sheet. */
    subtitle: String? = null,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val cornerPx = with(density) { LENS_CORNER_DP.dp.toPx() }
    // Frost radius in the pane's pixels: 9dp of blur is what reads as "the backdrop, without its detail", and
    // a pixel count would be half as strong on a 2x screen as on a 3x one.
    val blurPx = with(density) { 9.dp.toPx() }
    val shader = remember {
        // The SDK check is inline as well as inside lensAvailable(): lint reads the guard on the call itself,
        // and the whole shader chain is API 33 while the app runs on 26.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensAvailable()) {
            runCatching { newLensShader() }.getOrNull()
        } else null
    }
    val scope = rememberCoroutineScope()

    // The system's own "remove animations" switch outranks ours: a reader who has turned motion off should not
    // get a rippling pane from a setting they never found. Still draws the same lens, standing still.
    val context = LocalContext.current
    val systemAnimations = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
    // The slider's number, not a switch: 0 is plain refraction, 1 is fully liquid, and the shader scales every
    // flow term by it, so 0.4 really is a quarter-lagging pane rather than a rounding of "on".
    val amount = flow.coerceIn(0f, 1f) * if (systemAnimations > 0f) 1f else 0f
    val flowing = amount > 0.02f

    // A sheet may never grow past the status bar, and its body may never be cut off by the screen: Edit details
    // is taller than this phone, and before the cap it drew its title under the clock and lost its last field
    // below the fold with no way to reach it. The grabber and the title stay put; only the body scrolls.
    val cfg = LocalConfiguration.current
    val screenH = with(density) { cfg.screenHeightDp.dp.toPx() }
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    val maxSheetPx = (screenH - statusTop - with(density) { 28.dp.toPx() }).coerceAtLeast(screenH * 0.5f)

    // The sheet's rect in this layer's own pixels, published by the layout pass. The shader works in the same
    // space, so no coordinate translation is needed anywhere.
    var rect by remember { mutableStateOf<Rect?>(null) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableLongStateOf(0L) }
    // px per frame the sheet itself is travelling: smoothed, because one frame's delta is noise.
    var motion by remember { mutableStateOf(Offset.Zero) }
    // The settle flash's two numbers: how hard the pane was last moving, and the frame it moved on.
    var movePeak by remember { mutableFloatStateOf(0f) }
    var moveAt by remember { mutableLongStateOf(0L) }
    // Latched the first time the frame budget is missed; never cleared while the sheet is up.
    var lowQ by remember { mutableStateOf(false) }
    val progress = remember { Animatable(if (sheet != null) 1f else 0f) }

    fun close() {
        scope.launch {
            progress.animateTo(0f, tween(180))
            onDismiss()
        }
    }

    LaunchedEffect(sheet != null) {
        if (sheet != null) progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
        // A sheet that closes itself from its own button (Save, Create, Delete) flips [sheet] to null without
        // going through close(), and progress used to stay at 1: the pane was gone but the lens kept its
        // render effect on the whole screen, so the app came back as a frozen blur. Reset it here, and the
        // effect's own guard below ignores a null sheet as a second line of defence.
        else {
            progress.snapTo(0f)
            // The frame budget starts clean for the next sheet: a hitch in one sheet used to keep every sheet
            // after it in low quality until the screen was recreated.
            lowQ = false
        }
    }

    // One tick per frame while a sheet is up: the effect is rebuilt in the layer below, and the rim ripple
    // needs a clock. Cancelled the moment the sheet leaves, so a closed screen costs nothing.
    //
    // Gated on the shader and on "Liquid", not just on the sheet: a frame loop that never ends means Compose
    // never reports itself idle, and under test that is a 60-second hang on every assertion. Nothing ticks when
    // there is no shader to drive (every device below Android 13) or when the reader chose Still, and on a real
    // phone with Liquid on the loop is the point - that is the sheet flowing.
    if (shader != null && flowing && sheet != null) LaunchedEffect(Unit) {
        var last = 0L
        // Frame time, averaged slowly. A phone that cannot hold 60fps through seventeen taps gets nine instead:
        // the pane goes a shade softer and the sheet stays smooth, which is the trade the eye wants. One way
        // only - flipping between the two every second would read as flicker, and a dropped frame is not an
        // emergency once it has been answered.
        var avgMs = 16.7f
        // The opening frames pay for the shader's first compile, the window's first draw and the sheet's own
        // animation at once, and on a cold start they are late on any phone. Measured, they latched the whole
        // sheet into low quality over a hitch that was not the sheet's cost.
        var warmup = 8
        while (true) withFrameNanos { now ->
            frame = now
            if (last != 0L) avgMs += ((now - last) / 1_000_000f - avgMs) * 0.05f
            last = now
            if (warmup > 0) warmup-- else if (!lowQ && avgMs > 19f) lowQ = true
        }
    }

    BackHandler(sheet != null) { close() }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val r = rect
                val t = frame
                // The settle: a short damped flash timed from the last frame the pane actually moved, so a sheet
                // that lands flashes its rim once and goes quiet. Zero whenever nothing has moved.
                val sinceMove = (t - moveAt).coerceAtLeast(0L) / 1_000_000_000.0
                // Still glass has no frame clock - the loop above only runs for Liquid - so `t` stays 0 and the
                // settle flash would sit at full strength for as long as the sheet is up. No motion, no glint.
                val flash = if (flowing) (movePeak * exp(-sinceMove / 0.16) * cos(sinceMove * 34.5)).toFloat().coerceIn(0f, 1f) else 0f
                renderEffect = if (
                    sheet != null && shader != null && r != null && progress.value > 0.001f && r.height > 0f &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    lensEffect(
                        shader, r, cornerPx, blurPx, motion, amount,
                        (t % 1_000_000L) / 1000f, flash, lowQ,
                    )
                } else null
            },
        ) { content() }

        // Things the sheet must never refract, drawn in the host's own box so a caller does not have to add a
        // layer of its own: the shell's toast pill is the one user, and it has to stay legible over a lens.
        overlay?.invoke(this)

        if (sheet != null) {
            // The scrim dims the backdrop before the glass bends it, and it lives inside the same window so the
            // lens sees it. One number, shared with the frost path - a sheet should not go darker because the
            // phone got newer. The tint below carries the text's contrast, not this.
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = SHEET_SCRIM_LENS * progress.value))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = {},
                            onDragEnd = {
                                if (progress.value < 0.86f) close()
                                else scope.launch { progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                            },
                            onVerticalDrag = { _, dy -> scope.launch { progress.snapTo((progress.value - dy / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)) } },
                        )
                    }
                    // A tap on the page behind the sheet puts it away, which is the first thing a hand tries on
                    // a sheet it did not mean to open - and the drag above only ever answered a downward swipe.
                    .pointerInput(Unit) { detectTapGestures { close() } },
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, ((1f - progress.value) * heightPx).roundToInt()) }
                    .onSizeChanged { heightPx = it.height.toFloat() }
                    .onGloballyPositioned { c ->
                        val r = c.boundsInParent()
                        val dy = rect?.let { r.top - it.top } ?: 0f
                        // Smoothed and capped: a flick is up to 90px a frame, and the shader wants a trail,
                        // not a teleport.
                        motion = Offset(0f, (motion.y * 0.55f + dy * 0.45f).coerceIn(-48f, 48f))
                        // The settle flash is armed by real movement and timed from the frame it happened on;
                        // opening a sheet arms it too, which is why a sheet lands with a glint rather than
                        // just stopping.
                        if (abs(dy) > 0.5f) {
                            movePeak = (abs(dy) / 26f).coerceIn(0.25f, 1f)
                            moveAt = frame
                        }
                        rect = r
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = {},
                            onDragEnd = {
                                if (progress.value < 0.86f) close()
                                else scope.launch { progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                            },
                            onVerticalDrag = { _, dy -> scope.launch { progress.snapTo((progress.value - dy / heightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)) } },
                        )
                    }
                    // The cap comes before the paddings, not after them. Inside them it capped only the content:
                    // the 22dp bottom pad and the navigation inset rode on top of it, so the pane drew past the
                    // status bar by exactly that much - measured 26px higher at 2x type than at 1x, and a
                    // 3-button bar would put the grabber under the clock.
                    .heightIn(max = with(density) { maxSheetPx.toDp() })
                    .padding(horizontal = Dim.screenPad.dp).padding(bottom = 22.dp)
                    .navigationBarsPadding().imePadding(),
            ) {
                Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                    // One grabber for every sheet in the app, drawn in Overlays.kt: the lens path and the frost
                    // path used to draw two different pills, so switching phones changed the sheet's handle.
                    SheetGrabber()
                }
                if (title != null) Text(title, style = KType.h2, modifier = Modifier.padding(bottom = if (subtitle == null) 12.dp else 2.dp))
                if (subtitle != null) Text(
                    subtitle, style = KType.small.copy(color = K.mut), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                // Only the body may scroll, and only when it has to: a Column that fits is measured as it was,
                // so short sheets are unchanged to the pixel.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    sheet()
                }
            }
        }
    }
}
