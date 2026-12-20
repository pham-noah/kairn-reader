@file:OptIn(
    org.readium.r2.shared.ExperimentalReadiumApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package app.kairn.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.kairn.ui.kit.pressFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.R
import app.kairn.data.*
import app.kairn.ui.kit.*
import app.kairn.ui.theme.A
import app.kairn.ui.theme.*
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication

/*
 * The reader's sheets. They are stateless: everything they show comes in as a parameter and every
 * action goes out as a callback, so they can be previewed or tested on their own.
 */

@Composable
internal fun RowScope.ReaderTool(icon: ImageVector, label: String, ui: ReaderUi, live: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
        .pressFeedback(interaction)
        .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        // A live toggle behind "More" keeps the mint it has in the bar, so a running mode is not lost in there.
        val ink = if (live) A.accent else ui.chromeText
        SwapIcon(icon, label, ink, size = 22.dp); Text(label, color = ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

private val readerThemes = listOf(ThemeId.LIGHT, ThemeId.SEPIA, ThemeId.GRAY, ThemeId.DARK, ThemeId.BLACK)   // constant: not rebuilt per recomposition; ordered by page tone
private val pageModes = listOf(R.string.s_pages, R.string.s_scroll)
// A custom page and ink: ten tones and five inks make forty readable pairs without a colour wheel.
private val pageTones = listOf(0xFFF6F5F1, 0xFFEDE7DC, 0xFFD8D2C6, 0xFFBFC4C0, 0xFF8E959B,
                               0xFF6A737A, 0xFF4A5158, 0xFF3A4045, 0xFF24282C, 0xFF101214).map(Long::toInt)
private val inkTones = listOf(0xFF14171A, 0xFF3B4147, 0xFF6A7178, 0xFFD8DEE3, 0xFFF4F6F8).map(Long::toInt)

@Composable
private fun ColourDot(argb: Int, selected: Boolean, label: String, onClick: () -> Unit) = Box(
    // 48dp square of touch around a 28dp circle: 30dp wide was under the minimum and unnamed for TalkBack.
    Modifier.size(48.dp).clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
        .semantics { this.selected = selected; contentDescription = label },
    contentAlignment = Alignment.Center,
) {
    Box(
        Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(Color(argb))
            .border(if (selected) 2.dp else 1.dp, if (selected) A.accent else Color(0x66FFFFFF), androidx.compose.foundation.shape.CircleShape),
    )
}
private val columnModes = listOf(R.string.s_one_page, R.string.s_two_pages)

/** Reading aloud: the speed, the sleep timer, and the way out. Pause and resume stay on the bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TtsSheet(
    prefs: ReaderPrefs,
    sleepChoice: Int,                    // 0 = off, >0 minutes, -1 = end of chapter
    onRate: (Float) -> Unit,
    onSleep: (Int) -> Unit,
    onStop: () -> Unit,
    cast: app.kairn.data.BookCast = app.kairn.data.BookCast(),
    speakers: List<String> = emptyList(),
    onCastEnabled: (Boolean) -> Unit = {},
    onCastVoice: (String, Int) -> Unit = { _, _ -> },
    onPreview: (Int) -> Unit = {},
) {
    KControl(stringResource(R.string.s_speech_rate), stringResource(R.string.s_speech_rate_value, prefs.speechRate)) {
        KSlider(prefs.speechRate, onRate, 0.6f..2f, step = 0.1f)
    }
    Text(stringResource(R.string.s_speech_rate_hint), style = KType.small.copy(color = K.dim),
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 16.dp))
    // R-15. The one thing a reader wants from a voice at night is that it stops, so the choice is on the
    // sheet that is already open while it reads, not three screens away in Settings.
    Text(stringResource(R.string.s_sleep_timer), style = KType.small.copy(fontWeight = FontWeight.SemiBold),
        modifier = Modifier.padding(start = 4.dp))
    // Five choices, and the fifth was one scroll to the right that nothing announced. Wrapped, they are all
    // visible: Off / 15 / 30 / 45 / End of chapter.
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KChip(stringResource(R.string.s_off), sleepChoice == 0, { onSleep(0) })
        listOf(15, 30, 45).forEach { m -> KChip(stringResource(R.string.s_minutes_short, m), sleepChoice == m, { onSleep(m) }) }
        KChip(stringResource(R.string.s_end_of_chapter), sleepChoice < 0, { onSleep(-1) })
    }
    Text(stringResource(R.string.s_sleep_hint), style = KType.small.copy(color = K.dim),
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))

    // The differentiator, where the voice already lives: a switch, then one row per name the chapter found.
    // Each row is the narrator plus four slots, drawn as chips, so a wrong guess is one tap to fix.
    Column(Modifier.padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.s_character_voices), style = KType.title)
                Text(
                    if (speakers.isEmpty()) stringResource(R.string.s_cast_empty)
                    else pluralStringResource(R.plurals.s_speakers_found, speakers.size, speakers.size),
                    style = KType.small.copy(color = K.dim),
                )
            }
            KSwitch(cast.enabled, onCastEnabled)
        }
        // "Voice 2" is a recipe, not a taste, and the four chips below ask a reader to choose between four of
        // them blind. The pads are the same sentence in each voice, so the choice is made by ear - and drawn
        // above the rows they explain rather than in a settings screen three taps away.
        if (cast.enabled) VoiceLegend(onPreview)
        if (cast.enabled && speakers.isNotEmpty()) {
            Text(stringResource(R.string.s_cast_hint), style = KType.small.copy(color = K.dim),
                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 4.dp))
            // A bottom sheet clips rather than scrolls, and a cast is up to six rows of chips: on a short
            // phone the last rows (and the Stop button under them) would be off the bottom of the screen.
            Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
            val rows = minOf(speakers.size, 6)
            for (i in 0 until rows) {
                val name = speakers[i]
                val current = if (cast.voices[name] != null) cast.voices.getValue(name) else 1 + i % app.kairn.data.BookCast.SLOTS
                // The name was a weight(1f) column beside four chips, so it lost the fight for width and was
                // drawn as a single ellipsis - a row of voices with nobody's name on it. Stacked, it fits.
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(name, style = KType.small.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (slot in 1..app.kairn.data.BookCast.SLOTS) {
                        KChip(
                            stringResource(R.string.s_voice_n, slot),
                            current == slot,
                            { onCastVoice(name, slot) },
                        )
                    }
                    }
                }
            }
            }
            // The narrator always has slot 0 and is never a row: it is the voice that reads everything else.
            Text(
                stringResource(R.string.s_cast_narrator_note),
                style = KType.small.copy(color = K.dim), modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    KButton(stringResource(R.string.s_stop_reading), onStop, style = KButtonStyle.Secondary)
}

/** What a selection turned into when "Note" was tapped: the quoted text and its Locator JSON. */
class NoteTarget(val quote: String, val locator: String)

/** The note editor. The quoted text stays visible so it is obvious what the note belongs to. */
@Composable
internal fun NoteEditor(target: NoteTarget, initial: String = "", onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    if (target.quote.isNotBlank()) {
        Text(
            "“" + target.quote.take(180) + if (target.quote.length > 180) "…" else "",
            style = KType.quote.copy(color = K.mut),
            maxLines = 4,
            modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
        )
    }
    KField(text, { text = it }, label = stringResource(R.string.s_your_note), singleLine = false, minLines = 3)
    Spacer(Modifier.height(16.dp))
    KButton(stringResource(R.string.s_save_note), { onSave(text.trim()) }, enabled = text.isNotBlank())
}

// Readium ships no fonts of its own, so these are the families Android's WebView can resolve.
// The three app typefaces are declared to Readium in ReaderActivity, from assets/fonts. Their names are
// proper nouns and stay untranslated; Default and Mono are words and do not.
private val fontValues: List<String?> = listOf(null, "Literata", "Manrope", "Libron", "monospace")
private fun fontIndexOf(family: String?): Int = fontValues.indexOf(family).takeIf { it >= 0 } ?: 0
@Composable private fun fontLabel(i: Int): String = when (i) {
    0 -> stringResource(R.string.s_font_default)
    fontValues.lastIndex -> stringResource(R.string.s_font_mono)
    else -> fontValues[i]!!
}

@Composable
internal fun DisplaySheet(
    prefs: ReaderPrefs,
    onChange: (ReaderPrefs) -> Unit,
    showColumns: Boolean = true,
    onReset: (() -> Unit)? = null,
    onApplyToAll: (() -> Unit)? = null,
    // A bottom sheet clips, so the body scrolls inside a cap; the shots lift it to draw the sheet whole.
    maxHeight: Dp = 620.dp,
    onThemeAt: (app.kairn.data.ThemeId, androidx.compose.ui.geometry.Offset) -> Unit = { t, _ -> onChange(prefs.copy(theme = t)) },
) = Column(Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState())) {
    KThemeRow(readerThemes, prefs.theme, onPick = { t -> onChange(prefs.copy(theme = t)) },
        onPickAt = { t, c -> onThemeAt(t, c) })
    // Sits on top of the theme: the swatch row still decides the chrome, these two decide the page.
    // Two rows of fourteen dots said nothing about which was paper and which was ink; the label is the whole
    // difference between a palette and a wall of colour. "This book only" rides on the header line instead of
    // taking a line of prose underneath it.
    // Two labels on one line: "Custom colours" and "This book only" ran together as "coloursThis" once the type
    // grew, because the first had weight(1f) and no gap. The hint moves under the title when the line runs out.
    val wide = LocalDensity.current.fontScale >= 1.5f
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (wide) {
            Column {
                Text(stringResource(R.string.s_custom_colours), style = KType.small.copy(fontWeight = FontWeight.SemiBold))
                Text(stringResource(R.string.s_custom_colours_hint), style = KType.small.copy(color = K.dim))
            }
        } else {
            Text(stringResource(R.string.s_custom_colours), style = KType.small.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text(stringResource(R.string.s_custom_colours_hint), style = KType.small.copy(color = K.dim))
        }
    }
    // Scrollable: ten 48dp dots do not fit a 360dp sheet, and the last tone has to be reachable.
    ToneRow(stringResource(R.string.s_paper), pageTones, prefs.pageColor, R.string.s_page_tone) { onChange(prefs.copy(pageColor = it)) }
    ToneRow(stringResource(R.string.s_ink), inkTones, prefs.inkColor, R.string.s_ink_tone) { onChange(prefs.copy(inkColor = it)) }
    if (prefs.pageColor != null || prefs.inkColor != null) {
        KButton(stringResource(R.string.s_theme_colours), { onChange(prefs.copy(pageColor = null, inkColor = null)) },
            style = KButtonStyle.Ghost, small = true)
    }
    Spacer(Modifier.height(16.dp))
    KSegmented(pageModes.map { stringResource(it) }, if (prefs.scroll) 1 else 0, { onChange(prefs.copy(scroll = it == 1)) })
    if (prefs.scroll) {
        KControl(stringResource(R.string.s_scroll_speed), stringResource(R.string.s_dp_per_second, prefs.scrollSpeed.toInt())) {
            KSlider(prefs.scrollSpeed, { onChange(prefs.copy(scrollSpeed = it)) }, 20f..200f, step = 10f)
        }
    }
    // A phone has no room for two readable columns, so the choice is not offered there, and a value
    // stored on a tablet is not honoured on a phone either (see ReaderActivity.isTablet).
    if (showColumns) {
        KControl(stringResource(R.string.s_columns), if (prefs.twoPage) stringResource(R.string.s_two_pages) else stringResource(R.string.s_one_page)) {
            KSegmented(columnModes.map { stringResource(it) }, if (prefs.twoPage) 1 else 0, { onChange(prefs.copy(twoPage = it == 1)) })
        }
        Text(stringResource(R.string.s_two_pages_suits_a_tablet_or_a_wide_scree), style = KType.small.copy(color = K.dim), modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    }
    KControl(stringResource(R.string.s_typeface), fontLabel(fontIndexOf(prefs.fontFamily))) {
        KSegmented(fontValues.indices.map { fontLabel(it) }, fontIndexOf(prefs.fontFamily), {
            onChange(prefs.copy(fontFamily = fontValues[it]))
        })
    }
    KControl(stringResource(R.string.s_text_size), stringResource(R.string.value_percent, (prefs.fontScale * 100).toInt())) { KSlider(prefs.fontScale.toFloat(), { onChange(prefs.copy(fontScale = it.toDouble())) }, 0.7f..2.5f, step = 0.05f,
            brush = Brush.horizontalGradient(listOf(K.dim.copy(alpha = 0.35f), K.txt))) }
    KControl(stringResource(R.string.s_line_spacing), stringResource(R.string.s_2f).format(prefs.lineHeight)) { KSlider(prefs.lineHeight.toFloat(), { onChange(prefs.copy(lineHeight = it.toDouble())) }, 1.0f..2.2f, step = 0.05f) }
    KControl(stringResource(R.string.s_paragraph_spacing), stringResource(R.string.s_1f).format(prefs.paragraphSpacing)) { KSlider(prefs.paragraphSpacing.toFloat(), { onChange(prefs.copy(paragraphSpacing = it.toDouble())) }, 0f..2f, step = 0.1f) }
    KControl(stringResource(R.string.s_margins), stringResource(R.string.s_1f).format(prefs.margins)) { KSlider(prefs.margins.toFloat(), { onChange(prefs.copy(margins = it.toDouble())) }, 0.5f..2.5f, step = 0.1f) }
    KControl(stringResource(R.string.s_warm_light), stringResource(R.string.value_percent, (prefs.warmth * 100).toInt())) { KSlider(prefs.warmth, { onChange(prefs.copy(warmth = it)) }, accent = K.amber, step = 0.05f,
            brush = Brush.horizontalGradient(listOf(Color(0xFF6E90B4), K.amber))) }
    KControl(stringResource(R.string.s_brightness_this_app_only), if (prefs.brightness < 0) stringResource(R.string.s_system) else stringResource(R.string.value_percent, (prefs.brightness * 100).toInt())) { KSlider(if (prefs.brightness < 0) 0.5f else prefs.brightness, { onChange(prefs.copy(brightness = it.coerceAtLeast(0.05f))) }, 0.05f..1f, step = 0.05f,
            brush = Brush.horizontalGradient(listOf(Color.Black, Color(0xFFF2EDE4)))) }
    // The slider can only set an explicit level, so without this a book could never go back to following
    // the system brightness once the slider had been touched.
    if (prefs.brightness >= 0f) {
        KButton(stringResource(R.string.s_follow_the_system_brightness), { onChange(prefs.copy(brightness = -1f)) }, style = KButtonStyle.Ghost, small = true)
    }
    Spacer(Modifier.height(8.dp))
    KCard {
        KRow(stringResource(R.string.s_justify_text)) { KSwitch(prefs.justify, { onChange(prefs.copy(justify = it)) }) }
        KRow(stringResource(R.string.s_hyphenation), divider = true) { KSwitch(prefs.hyphens, { onChange(prefs.copy(hyphens = it)) }) }
        KRow(stringResource(R.string.s_vertical_text), divider = true) { KSwitch(prefs.vertical, { onChange(prefs.copy(vertical = it)) }) }
    }
    Text(stringResource(R.string.s_these_settings_are_remembered_for_this_b), style = KType.small.copy(color = K.dim), modifier = Modifier.padding(start = 4.dp, top = 12.dp))
    // Every slider here is sticky, so a book that has been fiddled with needs a way back to the app defaults.
    if (onReset != null) KButton(stringResource(R.string.s_reset_this_book_to_your_defaults), onReset, Modifier.padding(top = 10.dp), style = KButtonStyle.Ghost, small = true)
    if (onApplyToAll != null) KButton(stringResource(R.string.s_apply_to_every_book), onApplyToAll, Modifier.padding(top = 2.dp), style = KButtonStyle.Ghost, small = true)
}

/**
 * One palette with its name on the left. The label is a fixed-width gutter, so the paper dots and the ink dots
 * start at the same x and the pair reads as two settings rather than one long shelf of colour. Tapping the tone
 * that is already set clears it, which is the only way back to the theme's own page.
 */
@Composable
private fun ToneRow(label: String, tones: List<Int>, selected: Int?, toneName: Int, onPick: (Int?) -> Unit) {
    // The label is a 42dp gutter so the paper and ink dots start at the same x - which works until the type grows,
    // and "Paper" breaks into "Pa" and "per" in a gutter that never grew with it. Past 1.5x the name sits on its own
    // line above the dots; the pair still lines up, it just lines up vertically.
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Text(label, style = KType.small.copy(color = K.dim))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                tones.forEachIndexed { i, c ->
                    ColourDot(c, selected == c, stringResource(toneName, i + 1), { onPick(if (selected == c) null else c) })
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = KType.small.copy(color = K.dim), modifier = Modifier.width(42.dp))
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                tones.forEachIndexed { i, c ->
                    ColourDot(c, selected == c, stringResource(toneName, i + 1), { onPick(if (selected == c) null else c) })
                }
            }
        }
    }
}

@Composable
internal fun ContentsSheet(pub: Publication?, current: String?, onGo: (Locator) -> Unit) {
    val flat = remember(pub) {
        val out = mutableListOf<Pair<Link, Int>>()
        fun walk(ls: List<Link>, d: Int) {
            ls.forEach { out += it to d; walk(it.children, d + 1) }
        }
        walk(pub?.tableOfContents.orEmpty(), 0)
        out
    }
    // A TOC link and the reader's locator name the same chapter differently, so match on the key.
    val here = current?.let(ReaderLogic::chapterKey)
    val firstHere = remember(flat, here) { flat.indexOfFirst { ReaderLogic.chapterKey(it.first.href.toString()) == here } }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = firstHere.coerceAtLeast(0))
    // An EPUB with no nav document opened a titled sheet with nothing in it.
    if (flat.isEmpty()) {
        Text(stringResource(R.string.s_no_contents), style = KType.small.copy(color = K.dim))
        return
    }
    KCard { LazyColumn(Modifier.heightIn(max = 520.dp), state = state) {
        items(flat.size, key = { flat[it].first.href.toString() }) { i ->
            val (l, d) = flat[i]
            val isHere = here != null && ReaderLogic.chapterKey(l.href.toString()) == here
            if (i > 0) HorizontalDivider(color = K.line)
            Text(
                l.title ?: stringResource(R.string.s_untitled),
                style = if (isHere) KType.title.copy(color = A.accent) else KType.title,
                modifier = Modifier.fillMaxWidth().clickable { pub?.locatorFromLink(l)?.let(onGo) }.padding(start = (16 + d * 16).dp, end = 16.dp, top = 15.dp, bottom = 15.dp),
            )
        }
    } }
}

@Composable
internal fun SearchSheet(
    results: List<Locator>, busy: Boolean, canMore: Boolean,
    onQuery: (String) -> Unit, onMore: () -> Unit, onGo: (Locator) -> Unit,
    chapterTitles: Map<String, String> = emptyMap(),
    chapterOnly: Boolean = false,
    onChapterOnly: (Boolean) -> Unit = {},
    showChapterFilter: Boolean = false,
) {
    var q by remember { mutableStateOf("") }
    Column(Modifier.heightIn(max = 560.dp).imePadding()) {
        KField(q, { q = it; onQuery(it) }, placeholder = stringResource(R.string.s_search_in_this_book), leading = Icons.Default.Search)
        if (showChapterFilter) Row(Modifier.padding(top = 8.dp)) {
            KChip(stringResource(R.string.s_this_chapter_only), chapterOnly, { onChapterOnly(!chapterOnly) })
        }
        Spacer(Modifier.height(8.dp))
        // Three states, in order: working, a result count, nothing found, a short query. Results come first
        // because they are visible: an empty field over three hits with "Type at least three letters" under it
        // was what reopening the sheet actually rendered, and a label that contradicts the list below it is
        // worse than no label.
        val note = when {
            busy -> stringResource(R.string.s_searching)
            results.isNotEmpty() -> pluralStringResource(R.plurals.matches_found, results.size, results.size)
            q.length < 3 -> stringResource(R.string.s_type_three_letters)
            else -> stringResource(R.string.s_no_matches)
        }
        // Aligned to the field above, not 4dp in from it: the sheet's left edge is one line down the page.
        Text(note, style = KType.small, modifier = Modifier.padding(bottom = 6.dp))
        // Which chapter each hit is in, resolved once: a snippet alone does not say where you would land.
        val chapters = results.map { l ->
            chapterTitles[l.href.toString()] ?: chapterTitles[l.href.toString().substringAfterLast('/')]
        }
        // Keyed by position in the list, prefixed with the chapter: "show more" appends, so an index stays with
        // its row, but the href alone is not unique - two hits in one paragraph share a progression, and a
        // duplicate key is not a warning in a LazyColumn, it is an IllegalArgumentException at layout.
        LazyColumn { items(results.size, key = { i -> "${results[i].href}#$i" }) { i ->
            val l = results[i]
            // Printed only where it changes: three hits in one chapter said "The Valley" three times.
            val here = chapters[i].takeIf { it != chapters.getOrNull(i - 1) }
            Column(Modifier.fillMaxWidth().clickable { onGo(l) }.padding(vertical = 12.dp)) {
            if (here != null) Text(here, style = KType.label.copy(color = K.dim), maxLines = 1)
            Text(buildAnnotatedString {
                append("…" + l.text.before?.takeLast(30).orEmpty())
                // A SpanStyle background has no padding of its own, and the block butted straight against the
                // words either side - "...came off the salt marsh and the bird" read as "thesalt marshand". Two
                // thin spaces inside the span give the highlight the same breathing room a marker would.
                withStyle(SpanStyle(background = A.accent.copy(alpha = .3f))) { append(" " + l.text.highlight.orEmpty() + " ") }
                append(l.text.after?.take(40).orEmpty() + "…")
            }, color = K.txt)
            }
        }
        // A cap without a way past it reads as "that is all there is".
        if (canMore && !busy) item {
            KButton(stringResource(R.string.s_show_more_results), onMore, style = KButtonStyle.Secondary, small = true, modifier = Modifier.padding(top = 10.dp))
        }
        }
    }
}

/**
 * The four slots, heard rather than numbered. Each pad says the same sentence in one slot voice, which is what
 * makes the four comparable, and the chapter is given back where the sample interrupted it.
 */
@Composable
private fun VoiceLegend(onPreview: (Int) -> Unit) {
    val labels = listOf(
        R.string.s_voice_slot_deep, R.string.s_voice_slot_second,
        R.string.s_voice_slot_second_high, R.string.s_voice_slot_high,
    )
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            stringResource(R.string.s_voice_legend_title),
            style = KType.small.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        for (pair in listOf(1 to 2, 3 to 4)) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in pair.first..pair.second) {
                    VoicePad(slot, labels[slot - 1], onPreview, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun VoicePad(slot: Int, label: Int, onPreview: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val name = stringResource(R.string.s_voice_n, slot)
    Row(
        modifier.heightIn(min = 52.dp).background(K.surf, shape).border(1.dp, K.line, shape)
            .pressFeedback(interaction, pressedScale = 0.96f)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button) {
                onPreview(slot)
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(999.dp)).background(K.txt),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_play), null, tint = K.surf, modifier = Modifier.size(14.dp))
        }
        Column(Modifier.padding(start = 8.dp)) {
            Text(name, style = KType.small.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            Text(
                stringResource(label),
                style = KType.small.copy(color = K.dim), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
