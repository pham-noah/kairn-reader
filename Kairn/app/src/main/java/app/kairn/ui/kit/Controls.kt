package app.kairn.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.data.Ambient
import app.kairn.data.ThemeId
import app.kairn.ui.theme.A
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.Glass
import app.kairn.ui.theme.Solid
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface
import app.kairn.ui.theme.paintWash
import app.kairn.ui.theme.readerUi
import app.kairn.ui.theme.solidSurface
import app.kairn.ui.theme.solidTone
import app.kairn.data.Accent
import app.kairn.ui.theme.accentPalette
import app.kairn.ui.theme.washFor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp

/**
 * Chip: 44dp, 10dp radius; selected = light fill with dark ink.
 *
 * [centered] is for chips that share a row by weight rather than by their own width, where a naturally sized chip
 * would leave the label hanging at its left edge. It centres the label and count as one group and drops the
 * padding to 10dp, which is what lets three of them hold Want / Reading / Finished on one 411dp line.
 */
@Composable
fun KChip(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, count: Int? = null,
    centered: Boolean = false,
) {
    val shape = RoundedCornerShape(Dim.radiusChip.dp)
    val surface =
        if (glass && selected) Modifier.glassSurface(shape, fill = Color(0xEBF0F4F6), hairline = Color(0x40FFFFFF))
        else if (glass) Modifier.glassSurface(shape, fill = Glass.fill)
        else Modifier.solidSurface(shape, fill = if (selected) K.txt else K.surf, elevation = 3.dp)
    val interaction = remember { MutableInteractionSource() }
    // Chips had no haptics at all: nine call sites fired and this one, the control the library is made of, was
    // silent. A filter chip that changes what the shelf holds is at least the event a button's tick is for.
    val haptics = rememberHaptics()
    Row(
        modifier.heightIn(min = Dim.tap.dp).then(surface).pressFeedback(interaction, pressedScale = 0.95f)
            .pressLight(interaction, shape, 0.8f)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = { haptics.tick(); onClick() })
            .semantics { this.selected = selected }
            .padding(horizontal = if (centered) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, style = KType.title.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color(0xFF101316) else K.mut,
                maxLines = if (centered) 1 else Int.MAX_VALUE, softWrap = !centered,                overflow = if (centered) TextOverflow.Ellipsis else TextOverflow.Clip,
            )
            if (count != null) Text("$count", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color(0xFF4A5258) else K.dim)
        }
    }
}

/**
 * Segmented control: 12dp track with a stepped selected segment.
 *
 * [counts] puts a total beside each option the way a filter wants one. The totals are measured first and
 * dropped when the words alone need the room: a filter still filters without its count, and a word cut to
 * "Finishe..." to make space for a number is the wrong trade.
 */
@Composable
fun KSegmented(
    options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
    counts: List<Int>? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    val seg = modifier.fillMaxWidth().clip(shape).padding(3.dp)
    // The glass track gets an edge as well as a fill. On the library the well reads on its own, but inside a
    // glass sheet - where the panel is already 49% of the surface colour - a 26% black inset over it is almost
    // the same colour, and the chosen pill was left floating with nothing to sit in. Solid always had its
    // hairline; this is the glass track catching up.
    val track =
        if (glass) seg.background(Glass.well).border(1.dp, Glass.hairline, shape)
        else seg.background(Solid.bg).border(1.dp, Solid.line, shape)
    // The chosen segment wears exactly what a chosen chip wears - the near-white fill and dark ink from KChip,
    // which is also the mockup's `.seg .on`. It used to be a 20%-white wash with white text, and beside the
    // shelf chip above it the one control that says which books you are looking at was the one you could not
    // see: a 20% overlay over a dark well is a shade, not a selection.
    @Composable fun chosen(s: Shape): Modifier =
        if (glass) Modifier.glassSurface(s, fill = Color(0xEBF0F4F6), hairline = Color(0x40FFFFFF))
        else Modifier.solidSurface(s, fill = K.txt, elevation = 3.dp)
    val onInk = Color(0xFF101316)
    val onCount = Color(0xFF4A5258)
    // Five font names in five equal segments at 2x truncate to "Def... Lite... Ma...": a segment that cannot say
    // its own name is not a choice, it is a row of dotted lines. Past 1.5x a control with more than three options
    // becomes a column of full-width rows, where every name fits and the list reads top to bottom like the
    // choices it is. Two or three options still fit as segments at any size, and a segmented pair that became a
    // list would be a worse control than the one that was there.
    if (LocalDensity.current.fontScale >= 1.5f && options.size > 3) {
        Column(track, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                val segInteraction = remember { MutableInteractionSource() }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = Dim.tap.dp).clip(RoundedCornerShape(9.dp))
                        .pressFeedback(segInteraction, pressedScale = 0.97f)
                        .then(if (on) chosen(RoundedCornerShape(9.dp)) else Modifier)
                        .clickable(role = Role.RadioButton) { onSelect(i) }.semantics { this.selected = on },
                    contentAlignment = Alignment.Center,
                ) { Text(o, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = if (on) onInk else K.mut) }
            }
        }
    } else {
    BoxWithConstraints(track) {
        // The counts are the only thing that may give, and the measurement has to be made in the app's own
        // type: measuring 14sp in the platform default family said three cells held "Finished 1" and then the
        // row drew it past the right edge of the track at 1.5x. Manrope is wider than the fallback, so the
        // measurer is handed the real TextStyle, family and all.
        val density = LocalDensity.current
        val label = KType.button.copy(fontSize = 14.sp)
        val number = KType.label.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold)
        val measurer = rememberTextMeasurer()
        fun w(s: String, st: TextStyle) = measurer.measure(s, st, density = density).size.width
        val gap = with(density) { 2.dp.roundToPx() }
        val inner = with(density) { 6.dp.roundToPx() } + with(density) { 6.dp.roundToPx() }
        val room = with(density) { maxWidth.toPx() } - gap * (options.size - 1)
        val cell = room / options.size
        val widestWith = options.indices.maxOf { w(options[it], label) + with(density) { 6.dp.roundToPx() } + w("${counts?.getOrNull(it) ?: 0}", number) }
        val showCounts = counts != null && widestWith + inner <= cell
        // Below the width where even the words fit whole, the one line keeps its words and scrolls: a
        // segmented control that wrapped to a second row was the reported defect, and "Finishe..." is not the
        // name of the filter. The last cell is cut by the edge, which is the same affordance the collections
        // row uses to say there is more.
        val scroll = options.indices.any { w(options[it], label) + inner > cell }
        Row(
            Modifier.fillMaxWidth().then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            val segInteraction = remember { MutableInteractionSource() }
            Box(
                Modifier.then(if (scroll) Modifier else Modifier.weight(1f))
                    .heightIn(min = Dim.tap.dp).clip(RoundedCornerShape(9.dp))
                    .pressFeedback(segInteraction, pressedScale = 0.97f)
                    .pressLight(segInteraction, RoundedCornerShape(9.dp), 0.7f)
                    .then(if (on) chosen(RoundedCornerShape(9.dp)) else Modifier)
                    .clickable(role = Role.RadioButton) { onSelect(i) }.semantics { this.selected = on }
                    .then(if (scroll) Modifier.padding(horizontal = 14.dp) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(o, style = label, color = if (on) onInk else K.mut, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    // The mockup draws the total quieter than the word: it is a fact about the filter, not the
                    // filter itself.
                    if (showCounts && counts != null) {
                        Text(
                            "${counts[i]}", style = number,
                            color = if (on) onCount else K.dim,
                            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        }
    }
    }
}

/**
 * Picking tile: a DRAWN preview with its name under it, and a mint ring when chosen.
 *
 * The settings this replaces are ones a word cannot carry: "Glass or Solid" is opaque unless you can see the
 * panel, and "Glass"/"Solid" in a pill look identical either way. The preview is whatever the caller draws, so
 * the tile shows the real recipe rather than a picture of it.
 */
@Composable
fun KOptionTile(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    height: Int = 60, preview: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Dim.radiusRow.dp)
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    Column(
        modifier.heightIn(min = Dim.tap.dp).pressFeedback(interaction, pressedScale = 0.96f)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.RadioButton) {
                if (!selected) haptics.tick()
                onClick()
            }
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(height.dp).clip(shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) A.accent else K.line, shape)
                .padding(3.dp),
            contentAlignment = Alignment.Center, content = preview,
        )
        // Two lines, not one: three tiles across a phone leaves "Schedule" and スケジュール no room on a single
        // line at large type, and a clipped label is a tile with no name.
        Text(
            label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) K.txt else K.mut, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, lineHeight = 15.sp,
        )
    }
}

/**
 * "From the cover" has no colour of its own, so it is drawn as a sweep of the five - the wheel a cover is sampled
 * from. Shared by the accent row and the ambient row so the same idea looks the same in both.
 */
private val coverSweep = Brush.sweepGradient(
    listOf(Color(0xFF7EE0C3), Color(0xFF80B5EA), Color(0xFFC3A6F0), Color(0xFFE68B9B), Color(0xFFE8B45C), Color(0xFF7EE0C3)),
)

/** Ink over the sweep: the pastel wheel is light, so a white check on it disappears. */
private val coverInk = Color(0xFF0B0E10)

/**
 * Twenty-five stops at 15 degrees: at 30 the rail drew thirteen visible bands, which read as a legend rather than a
 * spectrum. Still one brush for the rail and one for the ring, so they cannot disagree about where orange sits. Shared by the hue rail and by the Custom dot's ring, so the two cannot disagree about
 * where orange sits.
 */
private val spectrumStops = (0..24).map { Color.hsv((it * 15f) % 360f, 0.62f, 0.92f) }

/**
 * Ambient swatch: the wash itself in a circle - the same blooms the backdrop paints, over the app's base colour.
 *
 * The strength is the one thing not to scale. A lead bloom lands near 19% of the base and is a smudge at 46dp, so the
 * dot is deliberately louder than the backdrop it stands for: its job is telling ten choices apart, and the strip at
 * the head of the section is the one that says what the wash looks like at the strength the reader picked. What is
 * NOT faked is the drawing - every bloom sits where the screen puts it, which is how Sunset (along the bottom) and
 * Ember (out of the corner) stay apart when their hues are six degrees from each other.
 *
 * Three choices are not a colour and take a mark instead: Custom carries the wheel it opens as a thin ring, Match is
 * half a wash with the bare backdrop through the other half, and Plain is an empty circle, which is what it means.
 */
@Composable
fun KAmbientSwatch(
    ambient: Ambient, label: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, hue: Int = 168, coverHue: Int? = null,
) {
    val wash = remember(ambient, hue, coverHue) { washFor(ambient, hue, coverHue, SWATCH_STRENGTH / Glass.WASH) }
    val accent = A.accent
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier.heightIn(min = Dim.tap.dp).pressFeedback(interaction, pressedScale = 0.94f)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape)
                .drawBehind {
                    val radius = size.minDimension / 2f
                    drawCircle(K.bg)
                    when (ambient) {
                        Ambient.PLAIN -> Unit
                        // The same sweep the accent row uses for "from the cover": one idea, one drawing. A half
                        // filled circle was tried and it read as a battery indicator, not as a colour taken from art.
                        Ambient.MATCH -> drawCircle(coverSweep)
                        else -> {
                            paintWash(wash)
                            if (ambient == Ambient.CUSTOM) {
                                drawCircle(
                                    Brush.sweepGradient(spectrumStops), radius = radius - 1.5.dp.toPx(),
                                    style = Stroke(3.dp.toPx()),
                                )
                            }
                        }
                    }
                }
                .border(if (selected) 2.dp else 1.dp, if (selected) accent else Color(0x33FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Default.Check, null, tint = if (ambient == Ambient.MATCH) coverInk else K.txt, modifier = Modifier.size(16.dp))
            }
        }
        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) K.txt else K.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * How loud a 46dp dot draws a recipe: loud enough that ten of them are ten different circles, and still short of a
 * flat colour so the blooms keep their shape. It multiplies nothing the reader set - a swatch is a swatch.
 */
private const val SWATCH_STRENGTH = 2.4f

/** Switch: 52x32 track, 24dp thumb. */
@Composable
fun KSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val track = animateColorAsState(if (checked) A.accent else if (glass) Color(0x29FFFFFF) else solidTone(K.switchOff), label = "track")
    val thumbX = animateDpAsState(if (checked) 24.dp else 4.dp, label = "thumb")
    // The 52x32 track is the LOOK; the tap target is the box around it, which must be the 48dp
    // minimum. The toggleable goes on the OUTER box, or the target is only the 32dp-tall track.
    val haptics = rememberHaptics()
    Box(
        modifier.heightIn(min = 48.dp).toggleable(
            value = checked, role = Role.Switch,
            // The tick belongs to the value changing, not to the finger arriving: a tap that lands on the same
            // value again should not buzz as if something happened.
            onValueChange = { v -> if (v != checked) haptics.toggle(); onChange(v) },
        ),
        contentAlignment = Alignment.Center,
    ) {
    Box(
        Modifier.size(52.dp, 32.dp).clip(CircleShape).background(track.value),
    ) {
        // The thumb is the same small piece of glass as a slider knob, so it gets the same two cues: a darker
        // edge where the surface turns away, and one rim. Without them a 24dp disc on a 32dp track is a dot.
        // Still no Modifier.shadow: that allocates a RenderNode, and there is one of these per switch.
        Box(
            Modifier.offset { IntOffset(thumbX.value.roundToPx(), 4.dp.roundToPx()) }.size(24.dp).clip(CircleShape)
                .background(if (checked) A.ink else Color(0xFFE8ECEE)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.55f to Color.Transparent,
                            0.88f to Color.Black.copy(alpha = 0.10f),
                            1f to Color.Black.copy(alpha = 0.26f),
                        ),
                        center = center, radius = r,
                    ),
                    radius = r,
                )
                drawCircle(color = Color.White.copy(alpha = 0.28f), radius = r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            }
        }
    }
    }
}

/** Radio row (used by restore: merge or replace). */
@Composable
fun KRadioRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 1.dp).size(22.dp).border(2.dp, if (selected) A.accent else Color(0xFF4A535B), CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(A.accent))
        }
        Column { Text(title, style = KType.title.copy(fontWeight = FontWeight.Bold)); Text(subtitle, style = KType.small) }
    }
}

/** Reading-theme swatch (onboarding and the reader's Display sheet). */
/**
 * One accent, as the colour itself. The dot is filled with the accent rather than outlined in it, because the choice
 * here is a fill - and the check sits in the accent's own ink, which is the pair the app will actually use.
 */
@Composable
fun KAccentSwatch(
    accent: Accent, label: String, selected: Boolean, onClick: () -> Unit,
    showLabel: Boolean = true, modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val palette = remember(accent) { accentPalette(accent) }
    // A solid dot would claim a colour the setting does not have, so "from the cover" is the sweep.
    val fill: Brush = if (accent == Accent.MATCH) coverSweep else androidx.compose.ui.graphics.SolidColor(palette.color)
    val ink = if (accent == Accent.MATCH) coverInk else palette.ink
    Column(
        modifier.heightIn(min = Dim.tap.dp)
            .clickable(role = Role.RadioButton) { haptics.tick(); onClick() }
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(fill),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Default.Check, null, tint = ink, modifier = Modifier.size(22.dp))
        }
        if (showLabel) Text(label, style = KType.small, color = if (selected) K.txt else K.dim)
    }
}

@Composable
fun KThemeSwatch(theme: ThemeId, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    val ui = readerUi(theme)
    val dotInteraction = remember { MutableInteractionSource() }
    Column(modifier.heightIn(min = 48.dp).pressFeedback(dotInteraction, pressedScale = 0.93f)
        .clickable(interactionSource = dotInteraction, indication = LocalIndication.current, role = Role.RadioButton, onClick = onClick)
        .semantics { this.selected = selected }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(ui.page)
                // A near-black page on a near-black sheet has no edge of its own: the unselected ring has to
                // carry the shape, so a dark swatch gets a lighter one than a light swatch does.
                .border(if (selected) 2.dp else 1.dp, if (selected) A.accent else if (ui.light) K.grab else Color(0xFF5B646C), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Default.Check, null, tint = ui.accent) }
        if (showLabel) {
            Text(theme.name.lowercase().replaceFirstChar(Char::uppercase), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected) K.txt else K.mut)
        }
    }
}

/**
 * The page tones, with names under them while there is room for the names.
 *
 * Three screens drew this row by hand - Settings, the Display sheet, onboarding - and none of them said what
 * happens when the type goes up. At 2x the five names ran together into "Light Sepia Gray Dark Black": one
 * line that names nothing, beside five dots that already carry their own colour. Past 1.5x the dots keep
 * their shape and the chosen name is printed once beneath them, because someone who has enlarged the type is
 * after confirmation, not a legend.
 */
@Composable
fun KThemeRow(
    themes: List<ThemeId>, selected: ThemeId, modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.SpaceBetween, onPick: (ThemeId) -> Unit,
) {
    val names = LocalDensity.current.fontScale < 1.5f
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement) {
            themes.forEach { t -> KThemeSwatch(t, t == selected, { onPick(t) }, showLabel = names) }
        }
        if (!names) {
            Text(
                selected.name.lowercase().replaceFirstChar(Char::uppercase),
                style = KType.small, color = K.mut,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center,
            )
        }
    }
}

/** Slider: 6dp track, 24dp pale thumb. [accent] is amber for the warm-light slider. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun KSlider(
    value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, modifier: Modifier = Modifier,
    accent: Color = A.accent, onFinished: (() -> Unit)? = null, trackColor: Color = K.track,
    description: String? = null, stateText: String? = null,
    /**
     * The rail painted as the thing it sets, instead of one flat accent fill: dark-to-lit for brightness,
     * cold-to-warm for the light, page-to-wash for how loud the ambient is. A plain slider says "some number
     * between two ends"; a painted one says which end is which without a label, which is the whole job.
     */
    brush: Brush? = null,
    /** Detent spacing for the hand: a tick each time the value crosses a step. 0 disables. */
    step: Float = 0f,
    /**
     * The knob. Defaults to the accent, because a knob is the one part of a slider that must be findable at a
     * glance; it used to be a fixed near-white, which vanished on the light and sepia reader chrome the moment
     * the slider stopped sitting on dark glass.
     */
    thumbColor: Color = accent,
) {
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val held by interaction.collectIsPressedAsState()
    // The knob lifts under the finger. It is the smallest possible "yes, I have it", and on a 24dp dot it is
    // the only place the gesture can be acknowledged at all.
    val onGlass = glass
    val knob by animateDpAsState(
        if (held) 30.dp else 24.dp,
        Motion.dp, label = "knob",
    )
    if (step > 0f) {
        // A tick per detent crossed. Without it a slider is silent until the finger stops, so a long rail is
        // one continuous guess; the tick turns it into countable notches.
        var mark by remember(range, step) { mutableIntStateOf(((value - range.start) / step).toInt()) }
        LaunchedEffect(value, range, step) {
            val next = ((value - range.start) / step).toInt()
            if (next != mark) { mark = next; haptics.tick() }
        }
    }
    Slider(
        value, onChange,
        modifier.heightIn(min = 32.dp).then(
            if (description == null) Modifier
            else Modifier.semantics { contentDescription = description; stateDescription = stateText.orEmpty() },
        ),
        valueRange = range, onValueChangeFinished = onFinished, interactionSource = interaction,
        colors = SliderDefaults.colors(thumbColor = thumbColor, activeTrackColor = accent, inactiveTrackColor = trackColor),
        thumb = {
            // The knob is a lens, not a dot. The rail shows *through* it, squeezed into a band at the lens's
            // middle, and the body is shaded spherically - two things that make a small solid piece of glass
            // instead of a painted circle. The rail's colour is known right here, so this is analytic: no backdrop
            // capture, no RenderEffect, one Canvas.
            Box(
                Modifier.size(knob).shadow(if (held) 6.dp else 2.dp, CircleShape)
                    .background(thumbColor, CircleShape),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val rim = 1.dp.toPx()
                    val bandH = (size.height * 0.15f).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = accent.copy(alpha = if (onGlass) 0.5f else 0.28f),
                        topLeft = Offset(size.width * 0.15f, center.y - bandH / 2f),
                        size = GSize(size.width * 0.70f, bandH),
                        cornerRadius = CornerRadius(bandH / 2f),
                    )
                    // The surface turns away from the viewer at the edge, and a turned surface is a darker one.
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.52f to Color.Transparent,
                                0.88f to Color.Black.copy(alpha = 0.14f),
                                1f to Color.Black.copy(alpha = 0.34f),
                            ),
                            center = center, radius = r,
                        ),
                        radius = r,
                    )
                    // One highlight, up and left, where a key light lands on a sphere this small.
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(0f to Color.White.copy(alpha = 0.30f), 1f to Color.Transparent),
                            center = Offset(size.width * 0.34f, size.height * 0.27f), radius = r * 0.62f,
                        ),
                        radius = r,
                    )
                    drawCircle(color = Color.White.copy(alpha = 0.30f), radius = r - rim / 2f, style = Stroke(rim))
                }
            }
        },
        // Material draws a stop indicator at the far end of the rail - a lone dot that, next to this 24dp knob,
        // reads as a second thumb sitting at the maximum. The rail is drawn here instead: one capsule filled to
        // the value, nothing else on it.
        track = { st ->
            val span = range.endInclusive - range.start
            val f = if (span <= 0f) 0f else ((st.value - range.start) / span).coerceIn(0f, 1f)
            if (brush == null) {
                // One rail language for the whole app. The travelled part is a lit capsule - brightest under the
                // thumb and falling away towards the start - with a hairline of light along the track's top edge.
                // A flat accent bar here and a painted gradient on the Flow slider read as two different controls
                // that happen to share a thumb.
                Canvas(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                    val radius = CornerRadius(size.height / 2f)
                    drawRoundRect(trackColor, size = GSize(size.width, size.height), cornerRadius = radius)
                    val filled = size.width * f
                    if (filled > 0.5f) {
                        drawRoundRect(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.55f), accent), startX = 0f, endX = filled,
                            ),
                            size = GSize(filled, size.height), cornerRadius = radius,
                        )
                    }
                    drawLine(
                        Color.White.copy(alpha = 0.10f),
                        Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1f,
                    )
                }
            } else {
                // The whole rail is the axis and nothing on it is filled: on a painted rail the gradient is the
                // label (cold to warm, dark to lit, quiet to loud) and the thumb is the only mark of position.
                // A fill over a gradient reads backwards - the travelled half is the dim half.
                Canvas(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                    drawRoundRect(brush, size = GSize(size.width, size.height), cornerRadius = CornerRadius(size.height / 2))
                }
            }
        },
    )
}

/**
 * A hue rail: the colour wheel laid flat, because a row of named washes cannot hold the one colour a reader has in
 * mind. The rail IS the spectrum rather than a slider with a rainbow painted behind it - a thumb on a hidden scale
 * asks the reader to guess where 197 degrees sits. Tap or scrub; the caller commits on release.
 */
@Composable
fun KHueStrip(
    hue: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}, description: String? = null,
) {
    val stops = spectrumStops
    val haptics = rememberHaptics()
    fun pick(x: Float, width: Int) = ((x / width.coerceAtLeast(1)) * 359f).roundToInt().coerceIn(0, 359)
    Box(
        modifier.fillMaxWidth().height(40.dp).then(
            if (description == null) Modifier
            else Modifier.semantics { contentDescription = description; stateDescription = "$hue°" },
        ).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // This rail owns a horizontal drag, and it sits inside the shell's tab swipe. A gesture that never
                // consumes its changes is handed to that parent once the move passes touch slop: the tab animated
                // away under the finger and the hue froze where the swipe began. Claiming each change keeps it.
                down.consume()
                var lastMark = hue / 30
                onChange(pick(down.position.x, size.width))
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    change.consume()
                    if (!change.pressed) break
                    val next = pick(change.position.x, size.width)
                    // A tick per 30 degrees: the rail has no detents, so the hand needs to hear where it landed.
                    val mark = next / 30
                    if (mark != lastMark) { lastMark = mark; haptics.tick() }
                    onChange(next)
                }
                onFinished()
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
            val r = size.height / 2f
            // An 8dp radius, not r: a bar whose corners are half its height is a pill, and the app does not have
            // pills. The rail is a control the width of the card, and it has to look like one.
            drawRoundRect(Brush.horizontalGradient(stops, startX = 0f, endX = size.width), cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()))
            // A ring, not a filled dot: at 26dp a solid thumb covers the colour it is standing on. The inside is
            // the hue it is on, so scrubbing changes the thumb as well as the rail - the one place a colour
            // control can show its value without a label.
            val x = (hue / 359f) * size.width
            drawCircle(Color(0xFF0E1114).copy(alpha = 0.45f), radius = r + 3f, center = Offset(x, r))
            drawCircle(Color.hsv(hue.toFloat(), 0.62f, 0.92f), radius = r - 1f, center = Offset(x, r))
            drawCircle(Color.White, radius = r - 0.5f, center = Offset(x, r), style = Stroke(width = 2.5f))
        }
    }
}

/** Label on the left, live value on the right, then the slider. */
@Composable
fun KControl(label: String, valueText: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 16.dp)) {
        // "Brightness, this app only" beside "System" is one line at 1x and "onlySyste" at 2x - the two labels run
        // into each other and neither can be read. Past 1.5x the value takes its own line, right-aligned, where it
        // still sits above the slider it belongs to.
        if (LocalDensity.current.fontScale >= 1.5f) {
            Text(label, style = KType.label.copy(color = K.txt))
            Text(valueText, style = KType.small, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = KType.label.copy(color = K.txt)); Text(valueText, style = KType.small)
            }
        }
        content()
    }
}

/**
 * One preset, drawn: a glyph that shows the thing itself beside its name.
 *
 * The reading presets put four numbers on four sliders; this is the same choice as a page whose lines are the size
 * and spacing it will give you. The bar presets draw the bar. A tile that has to be read out of a caption is the
 * defect this replaces.
 *
 * [wide] is for large type: three across a phone cannot hold "Comfortable" at 2.0x - it ellipsised to "Comfor..." in
 * the shot - so past 1.5x the row becomes a column of full-width tiles with the glyph on the left and the name with
 * room to wrap.
 */
@Composable
fun KPresetTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    glyph: @Composable () -> Unit,
) {
    val haptics = rememberHaptics()
    val accent = A.accent
    val fill = if (selected) lerp(K.surf2, accent, 0.10f) else K.surf
    Column(
        modifier
            .clip(RoundedCornerShape(Dim.card.dp))
            .solidSurface(RoundedCornerShape(Dim.card.dp), fill = fill, elevation = if (selected) 2.dp else 4.dp)
            .then(
                if (selected) Modifier.border(1.dp, accent, RoundedCornerShape(Dim.card.dp)) else Modifier
            )
            .clickable(role = Role.RadioButton) { haptics.tick(); onClick() }
            .semantics { this.selected = selected }
            .padding(
                start = if (wide) 14.dp else 6.dp,
                end = if (wide) 14.dp else 6.dp,
                top = if (wide) 8.dp else 10.dp,
                bottom = if (wide) 8.dp else 10.dp,
            ),
        horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (wide) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 52.dp, height = 44.dp), contentAlignment = Alignment.Center) { glyph() }
                Text(
                    label, style = KType.body, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (selected) K.txt else K.mut, modifier = Modifier.padding(start = 12.dp),
                )
            }
        } else {
            Box(Modifier.height(56.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { glyph() }
            Text(
                label, style = KType.small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, color = if (selected) K.txt else K.mut,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** A page at the size, leading and margin the preset gives: the glyph is the setting. */
@Composable
fun PageGlyph(fontScale: Double, lineHeight: Double, margins: Double, modifier: Modifier = Modifier) {
    val ink = K.mut
    val edge = K.line
    Canvas(modifier.size(width = 40.dp, height = 52.dp)) {
        val unit = size.height / 52f
        val margin = margins.coerceIn(0.5, 2.5).toFloat()
        val pad = size.width * (0.30f - (margin - 0.5f) / 2f * 0.16f)
        val scale = fontScale.coerceIn(0.7, 2.5).toFloat()
        val stroke = (2.2f + (scale - 0.7f) / 1.8f * 3.4f) * unit
        val gap = stroke * (0.75f + lineHeight.toFloat() * 0.55f)
        // The page, then four lines: thickness is the type size, gap is the leading, and the inset is the margin.
        drawRoundRect(
            color = edge, topLeft = Offset(0f, 0f), size = size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.5f * unit, 3.5f * unit),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4f * unit),
        )
        var y = pad * 0.9f + stroke
        var i = 0
        while (y < size.height - pad * 0.5f) {
            // The last line of a paragraph is short, the way a real page breaks.
            val w = if (i == 3) size.width - pad * 2 - (size.width - pad * 2) * 0.34f else size.width - pad * 2
            drawRoundRect(
                color = ink, topLeft = Offset(pad, y),
                size = Size(w, stroke),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke * 0.5f, stroke * 0.5f),
            )
            y += stroke + gap
            i++
        }
    }
}

/**
 * The bar, drawn: the first two slots lit and carrying the mark of the tool that is in them, then More.
 *
 * The first version lit two pills whichever preset it was asked to draw, which is three pictures of the same thing -
 * the labels were doing all the work. Each slot now carries its tool's mark, so the three arrangements differ for
 * the reason they differ in the app: Contents and Search in one, Read aloud and Auto scroll in another.
 */
@Composable
fun BarGlyph(order: List<app.kairn.data.BarItem>, hidden: Set<app.kairn.data.BarItem>, modifier: Modifier = Modifier) {
    val accent = A.accent
    val shown = order.filterNot { it in hidden }
    val slots = shown.take(app.kairn.data.BarItem.MAIN_SLOTS)
    val more = shown.size - slots.size
    Canvas(modifier.size(width = 52.dp, height = 40.dp)) {
        val unit = size.width / 52f
        val h = 14f * unit
        val r = h * 0.30f
        val cy = size.height / 2
        // The bar itself.
        drawRoundRect(
            color = K.line, topLeft = Offset(0f, cy - h / 2), size = Size(size.width, h),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
        )
        val moreW = if (more > 0) 10f * unit else 0f
        val slotW = (size.width - 6f * unit - moreW) / slots.size.coerceAtLeast(1)
        val mark = lerp(K.surf, Color(0xFF000000), 0.55f)
        var x = 3f * unit
        slots.forEach { item ->
            drawRoundRect(
                color = accent, topLeft = Offset(x, cy - h * 0.40f), size = Size(slotW - 2f * unit, h * 0.80f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.7f, r * 0.7f),
            )
            drawBarMark(item, Offset(x + (slotW - 2f * unit) / 2, cy), h * 0.30f, unit, mark)
            x += slotW
        }
        // Everything past the two slots waits behind More, and says how much is waiting.
        if (more > 0) {
            repeat(minOf(more, 3)) {
                drawCircle(K.dim, radius = 1.4f * unit, center = Offset(x + 4f * unit, cy + (it - 1) * 3.2f * unit))
            }
        }
    }
}

/** One mark per tool, small enough to sit inside a 14dp pill and distinct enough to tell the three presets apart. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBarMark(
    item: app.kairn.data.BarItem,
    c: Offset,
    s: Float,
    unit: Float,
    ink: Color,
) {
    val w = 1.3f * unit
    when (item) {
        // Three short lines: a table of contents.
        app.kairn.data.BarItem.CONTENTS -> repeat(3) {
            val y = c.y - s * 0.55f + it * s * 0.55f
            drawLine(ink, Offset(c.x - s * 0.7f, y), Offset(c.x + s * 0.7f, y), w)
        }
        // A lens with a handle.
        app.kairn.data.BarItem.SEARCH -> {
            drawCircle(ink, radius = s * 0.45f, center = Offset(c.x - s * 0.15f, c.y - s * 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            drawLine(ink, Offset(c.x + s * 0.2f, c.y + s * 0.2f), Offset(c.x + s * 0.7f, c.y + s * 0.7f), w)
        }
        // A speaker: the triangle.
        app.kairn.data.BarItem.READ_ALOUD -> {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x - s * 0.6f, c.y - s * 0.30f)
                lineTo(c.x - s * 0.1f, c.y - s * 0.30f)
                lineTo(c.x + s * 0.55f, c.y - s * 0.75f)
                lineTo(c.x + s * 0.55f, c.y + s * 0.75f)
                lineTo(c.x - s * 0.1f, c.y + s * 0.30f)
                lineTo(c.x - s * 0.6f, c.y + s * 0.30f)
                close()
            }
            drawPath(path, ink)
        }
        // A capital A: two legs and a bar.
        app.kairn.data.BarItem.DISPLAY -> {
            drawLine(ink, Offset(c.x - s * 0.6f, c.y + s * 0.6f), Offset(c.x, c.y - s * 0.65f), w)
            drawLine(ink, Offset(c.x + s * 0.6f, c.y + s * 0.6f), Offset(c.x, c.y - s * 0.65f), w)
            drawLine(ink, Offset(c.x - s * 0.32f, c.y + s * 0.12f), Offset(c.x + s * 0.32f, c.y + s * 0.12f), w)
        }
        // An arrow running down a page.
        app.kairn.data.BarItem.AUTO_SCROLL -> {
            drawLine(ink, Offset(c.x, c.y - s * 0.75f), Offset(c.x, c.y + s * 0.5f), w)
            drawLine(ink, Offset(c.x - s * 0.4f, c.y + s * 0.1f), Offset(c.x, c.y + s * 0.55f), w)
            drawLine(ink, Offset(c.x + s * 0.4f, c.y + s * 0.1f), Offset(c.x, c.y + s * 0.55f), w)
        }
        // A note: a box with a line under it.
        app.kairn.data.BarItem.NOTES -> {
            drawRoundRect(
                ink, topLeft = Offset(c.x - s * 0.6f, c.y - s * 0.6f), size = Size(s * 1.2f, s * 1.05f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.2f, s * 0.2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(w),
            )
            drawLine(ink, Offset(c.x - s * 0.3f, c.y + s * 0.7f), Offset(c.x + s * 0.5f, c.y + s * 0.7f), w)
        }
    }
}
