package app.kairn.ui.screens

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.withContext

import kotlinx.coroutines.delay

import app.kairn.data.BookSearch

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.runtime.LaunchedEffect

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import app.kairn.ui.kit.pressFeedback
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairn.R
import app.kairn.data.Book
import app.kairn.data.EpubMeta
import app.kairn.data.Status
import app.kairn.data.Store
import app.kairn.ui.kit.*
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface
import app.kairn.ui.theme.solidSurface
import app.kairn.ui.theme.A
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.ambientWash

private enum class SortBy(@androidx.annotation.StringRes val label: Int) {
    RECENT(R.string.s_sort_recent), TITLE(R.string.s_sort_title), AUTHOR(R.string.s_sort_author), ADDED(R.string.s_sort_added),
    SERIES(R.string.s_sort_series),
}

/** Row shapes for the grid, so Lazy can reuse slots when the library list changes. */
/** Enums are not Bundle values; their names are, and a name survives the tab switch that reset the filter. */
private val StatusSaver = Saver<Status?, String>(
    save = { it?.name.orEmpty() },
    restore = { it.takeIf(String::isNotEmpty)?.let(Status::valueOf) },
)

private val SortSaver = Saver<SortBy, String>(
    save = { it.name },
    restore = { SortBy.valueOf(it) },
)

private const val CT_GRID = 0
private const val CT_LIST = 1

/**
 * The tick on a picked book in selection mode. A rounded square, not the cover's "finished" circle:
 * the two share a corner and would read as the same badge.
 */
@Composable
private fun PickMark(modifier: Modifier = Modifier) =
    Box(modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(A.accent), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Check, null, tint = A.ink, modifier = Modifier.size(16.dp))
    }

/** Every collection a book can join: the shelves that exist plus any a book already carries. */
private fun knownCollections(books: List<Book>, shelves: List<String>): List<String> =
    (shelves + books.flatMap { it.collections }).distinct().sortedBy { it.lowercase() }

/** Chips over existing names (collections or tags), so books join one instead of a near-duplicate being typed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameChips(
    known: List<String>,
    cols: Set<String>,
    emptyHint: String? = null,
    onToggle: (String) -> Unit,
) {
    if (known.isEmpty()) {
        Text(emptyHint ?: stringResource(R.string.s_no_collections_hint), style = KType.small, modifier = Modifier.padding(start = 4.dp))
        return
    }
    Box(Modifier.heightIn(max = 168.dp).verticalScroll(rememberScrollState())) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            known.forEach { name -> KChip(name, name in cols, { onToggle(name) }) }
        }
    }
}

/** Holds item callbacks so lambdas stay stable across recompositions (unstable ones block skipping). */
@androidx.compose.runtime.Stable
private class LibActions(
    val open: (Book) -> Unit,
    val longPress: (Book) -> Unit,
)

/**
 * Grid cell. A separate composable on purpose: an inlined cell body inside `items {}` is recomposed
 * with the grid and cannot be skipped. Parameterised with stable types (Book, Store, LibActions).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridBookCell(b: Book, store: Store, actions: LibActions, selected: Boolean) {
    val cellInteraction = remember { MutableInteractionSource() }
    val held by cellInteraction.collectIsPressedAsState()
    Column(
        Modifier.pressFeedback(cellInteraction, pressedScale = 0.96f)
            // Merged, because a cell is one thing: to a screen reader it was four nodes, and the one carrying the
            // tap and the long press had no name at all - the title and author were siblings of it, not children.
            .semantics(mergeDescendants = true) {}
            .combinedClickable(interactionSource = cellInteraction, indication = LocalIndication.current, onClick = { actions.open(b) }, onLongClick = { actions.longPress(b) }),
    ) {
        Box {
            KCover(b, store.thumbFile(b.id).path, Modifier.fillMaxWidth(), fallbackPath = store.coverFile(b.id).path, pressed = held)
            // Picked: a mint ring around the cover, so it reads as "selected" and not as the finished badge.
            if (selected) {
                val shape = remember { RoundedCornerShape(topStart = 8.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 8.dp) }
                Box(Modifier.matchParentSize().border(2.dp, A.accent, shape))
                PickMark(Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
        }
        // A book with no artwork gets a cover the app draws, with its title and author already on it. Printing
        // both again underneath said the same thing twice, in a lighter weight, one line lower.
        val art = remember(b.id) { File(store.thumbFile(b.id).path).exists() || File(store.coverFile(b.id).path).exists() }
        if (art) {
            // Two lines reserved, not just two allowed: maxLines caps the overflow but leaves a one-line title
            // in an 18sp box shorter than its neighbour's, so a shelf of mixed titles has ragged baselines from
            // the second row down. minLines holds every cell's text block to the same height.
            Text(b.title, style = KType.body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 18.sp), minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
            Text(b.author, fontSize = 14.sp, color = K.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        // The strip says "somewhere in"; the number says where. It sits outside the artwork test on purpose: a
        // book with no cover still knows how far you are into it, and the list rows and the Recent strip print
        // this same line. The grid was the one view that made you open the book to find out.
        if (b.progress > 0f && b.status != Status.FINISHED) {
            Text(
                stringResource(R.string.s_list_percent_read, (b.progress.coerceIn(0f, 1f) * 100).toInt()),
                fontSize = 12.sp, color = K.dim, maxLines = 1,
                modifier = Modifier.padding(top = if (art) 2.dp else 6.dp),
            )
        }
        // Only where there is one: a series line on every book would be a column of nothing.
        EpubMeta.seriesLabel(b.series, b.seriesIndex)?.let { label ->
            Text(label, fontSize = 12.sp, color = A.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** List row. Same extraction rationale as [GridBookCell]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListBookRow(b: Book, store: Store, actions: LibActions, selected: Boolean) {
    val rowInteraction = remember { MutableInteractionSource() }
    val held by rowInteraction.collectIsPressedAsState()
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.combinedClickable(interactionSource = rowInteraction, indication = LocalIndication.current, onClick = { actions.open(b) }, onLongClick = { actions.longPress(b) }).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selected) PickMark()
        KCover(b, store.thumbFile(b.id).path, Modifier.width(46.dp), compact = true, fallbackPath = store.coverFile(b.id).path, pressed = held)
        Column(Modifier.weight(1f)) {
            // No minLines here, unlike the grid: rows are stacked, so nobody compares their baselines, and
            // reserving a second line in a list is a visible hole between every title and its author.
            Text(b.title, style = KType.title.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(b.author, style = KType.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            EpubMeta.seriesLabel(b.series, b.seriesIndex)?.let { label ->
                Text(label, style = KType.small, color = A.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val (t, warn) = when {
                b.missing -> stringResource(R.string.s_list_file_missing) to true
                b.broken -> stringResource(R.string.s_list_broken) to true
                b.status == Status.FINISHED -> stringResource(R.string.s_list_finished) to false
                b.progress > 0f -> stringResource(R.string.s_list_percent_read, (b.progress * 100).toInt()) to false
                else -> stringResource(R.string.s_list_not_started) to false
            }
            Text(t, fontSize = 14.sp, color = if (warn) K.amber else K.dim, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    store: Store, shelf: String?, onShelf: (String?) -> Unit,
    onOpen: (Book) -> Unit, onAdd: () -> Unit, onPickFolder: () -> Unit, onPickBook: () -> Unit,
    onBackup: () -> Unit = {},
    onOpenAt: (Book, String) -> Unit = { _, _ -> },
    /** "Read again": open a finished book at page one. The AppShell turns this into EXTRA_RESTART. */
    onReadAgain: (Book) -> Unit = {},
    /** The book's own page needs to re-read an OPF imported before 1.0; null in tests. */
    library: app.kairn.data.Library? = null,
    /**
     * A filter the screen opens with, so a review copy can show the filter's own chosen state. Every shot of
     * this screen used to have nothing selected, which meant the "on" cell of the status control was the one
     * thing nobody had ever looked at.
     */
    initialStatus: Status? = null,
) {
    val toast = LocalToast.current
    val ctx = LocalContext.current
    // Lifecycle-aware: while the reader is on top it saves position every few seconds (emitting `books`).
    // collectAsState() would re-filter and re-sort the library behind it; this stops until the screen shows.
    val books by store.books.collectAsStateWithLifecycle()
    // Observable: an empty library emits nothing on `books`, so the first read finishing must be a state
    // change of its own or the empty state never replaces the placeholder.
    val loaded by store.loaded.collectAsStateWithLifecycle()
    // Saved rather than remembered: the tab host keeps this screen's state while another tab is up, so a
    // search, a filter and a scroll position come back as they were instead of resetting to the top.
    var query by rememberSaveable { mutableStateOf("") }
    // Full-text hits live beside the title filter: the same field searches the text once it has 3 characters.
    var hits by remember { mutableStateOf<List<BookSearch.Hit>>(emptyList()) }
    var scanned by remember { mutableStateOf(0 to 0) }
    var scanBusy by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        hits = emptyList()
        scanned = 0 to 0
        scanBusy = false
        if (query.trim().length < 3) return@LaunchedEffect
        delay(500)                                  // typing is not a search yet
        scanBusy = true
        val kairn = ctx.applicationContext as app.kairn.KairnApp
        withContext(Dispatchers.IO) {
            // Hits are collected in a plain list and published in batches: one state write per hit re-ran the
            // header (and copied the whole list) hundreds of times per search.
            val found = ArrayList<BookSearch.Hit>()
            BookSearch.run(
                books, query, readium = kairn.readium,
                index = kairn.searchIndex,
                onProgress = { done, total -> scanned = done to total },
                emit = { hit ->
                    found += hit
                    if (found.size % 12 == 0) hits = ArrayList(found)
                },
            )
            hits = ArrayList(found)
        }
        val recent = query.trim()
        if (recent.length >= 3) store.saveSettings { s ->
            s.copy(
                recentSearches = (listOf(recent) + s.recentSearches.filterNot { it.equals(recent, ignoreCase = true) }).take(5),
            )
        }
        scanBusy = false
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable(stateSaver = StatusSaver) { mutableStateOf<Status?>(initialStatus) }
    // rememberSaveable survives a tab switch and a rotation but not the process; someone who reads in list
    // mode had to switch back on every launch, so the mode is a setting now.
    val cfg by store.settings.collectAsStateWithLifecycle()
    var grid by rememberSaveable { mutableStateOf(cfg.grid) }
    // Seeded from the setting for the same reason as the view mode: sorted by author once and then relaunched
    // is how somebody browses. The saved value still wins inside a session, so a tab switch keeps it.
    var sort by rememberSaveable(stateSaver = SortSaver) {
        mutableStateOf(SortBy.entries.firstOrNull { it.name == cfg.sort } ?: SortBy.RECENT)
    }
    var sortMenu by remember { mutableStateOf(false) }
    // The reading record lives one tap from the shelf it describes: a chart in the header, not a row buried
    // three screens deep in Settings.
    var statsOpen by remember { mutableStateOf(false) }
    val stats by store.stats.collectAsStateWithLifecycle()
    var sortFlipped by rememberSaveable(sort) { mutableStateOf(cfg.sortFlipped) }
    var problem by remember { mutableStateOf<Book?>(null) }
    var actions by remember { mutableStateOf<Book?>(null) }
    var editing by remember { mutableStateOf<Book?>(null) }
    var details by remember { mutableStateOf<Book?>(null) }
    var quickAdd by remember { mutableStateOf<Book?>(null) }   // "add this book to a collection" chips
    // Selection mode: tick several books, then put them all into one collection.
    var selecting by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bulkTo by remember { mutableStateOf(false) }
    var bulkTag by remember { mutableStateOf(false) }
    var confirmBulkRemove by remember { mutableStateOf(false) }
    // One question, asked by the screen instead of by a sheet: the row that removes a book exists in two sheets
    // (lensed and frost), and it asked in one of them and not in the other.
    var confirmRemove by remember { mutableStateOf<Book?>(null) }
    val shelves by store.settings.collectAsStateWithLifecycle()
    val knownCols = remember(books, shelves.shelves) { knownCollections(books, shelves.shelves) }
    // Tags, the same way: every tag a book carries plus any created but not yet applied.
    val knownTags = remember(books, shelves.extraTags) {
        (shelves.extraTags + books.flatMap { it.tags }).distinct().sortedBy { it.lowercase() }
    }

    // `shelf` is a parameter: a bare read inside remember{ derivedStateOf } would capture the first
    // value forever; rememberUpdatedState keeps reading the current one.
    val currentShelf by rememberUpdatedState(shelf)
    val filtering by remember { derivedStateOf { query.isNotBlank() || status != null || currentShelf != null } }
    // Derive the visible list once per data change, outside the recomposition path: derivedStateOf reads
    // its dependencies (books, filters) and recomputes only when one changes, not on every scroll frame.
    // "Continue reading" as a shelf instead of one card: the last few books, newest first, so the one you
    // were in is not the only one you can get back to without searching.
    val recent by remember {
        derivedStateOf {
            // A finished book is done: it stays in the grid, but it is not something to continue.
            books.filter { it.lastRead > 0 && !it.missing && !it.broken && it.status != Status.FINISHED }
                .sortedByDescending { it.lastRead }
                .take(8)
        }
    }
    // The one open loop: the most recent book that is still unfinished. A finished or missing newest book
    // steps aside for the next one, so there is always exactly one place to go back to - the cliffhanger
    // the shelf below is a list of, made into a single door. Off (or nothing left to resume) draws nothing
    // and the shelf below carries the library as it always did.
    val resumeBook by remember {
        derivedStateOf {
            books.filter { it.lastRead > 0 && !it.missing && !it.broken && it.status != Status.FINISHED }
                .maxByOrNull { it.lastRead }
        }
    }
    val shown by remember {
        derivedStateOf {
            // Read currentShelf inside the lambda: plain vals captured at first composition would be stale.
            val shelf = currentShelf
            books.filter { b ->
                (shelf == null || shelf in b.collections || shelf in b.tags) && (status == null || b.status == status) &&
                    (query.isBlank() || b.title.contains(query, true) || b.author.contains(query, true))
            }.sortedWith(run {
                val natural: Comparator<Book> = when (sort) {
                    SortBy.RECENT -> compareByDescending<Book> { it.lastRead }.thenByDescending { it.added }
                    SortBy.TITLE -> compareBy { it.title.lowercase() }
                    SortBy.AUTHOR -> compareBy { it.author.lowercase() }
                    SortBy.ADDED -> compareByDescending<Book> { it.added }
                    // A series is a shelf: its books together, in its own order, and everything else after
                    // them by title. The sentinel is the last character a title can start with, so a book
                    // outside any series can never sort among the series.
                    SortBy.SERIES -> compareBy<Book>({ it.series?.lowercase() ?: "\uFFFF" }, { it.seriesIndex ?: 0.0 }, { it.title.lowercase() })
                }
                if (sortFlipped) natural.reversed() else natural
            })
        }
    }
    // A filter can hide a book that is already ticked; a bulk delete must never reach what is off screen.
    LaunchedEffect(status, currentShelf, query) { picked = picked.intersect(shown.map { it.id }.toSet()) }
    val statusCounts by remember { derivedStateOf { books.groupingBy { it.status }.eachCount() } }
    // The LibActions holder is created once, so a captured callback would be frozen at its first value.
    // rememberUpdatedState reads the current one while keeping the holder stable.
    val currentOpen by rememberUpdatedState(onOpen)
    val haptics = rememberHaptics()
    val actions_ = remember {
        // One pick-toggle, shared by taps and long presses while selection mode is on.
        fun pick(b: Book) { picked = if (b.id in picked) picked - b.id else picked + b.id }
        LibActions(
            open = { b ->
                haptics.tick()
                if (selecting) pick(b) else if (b.missing || b.broken) problem = b else currentOpen(b)
            },
            // A long press is the one gesture with no other feedback: the sheet arrives, but only after the
            // finger has waited, so the wait itself gets the bump.
            longPress = { b -> haptics.longPress(); if (selecting) pick(b) else actions = b },
        )
    }

    // Android's type scale goes to 2.0. At 1.0 and 1.3 every row here fits; at 2.0 the count was cut to
    // "3 b...", the backup nudge to "No back...", and a cover title broke mid-word. Two of those are rows
    // carrying a caption AND a control, so past 1.5 the control gives up its words and keeps its icon.
    val bigType = LocalDensity.current.fontScale >= 1.5f

    @Composable fun Header() = Column {
        // No mark beside the title: a 30dp glyph next to a 30sp word turns a title row into a business card, and the
        // tab is already the app's name. The four actions are GLYPHS in that title row - they were four 44dp
        // circles floating on the wash, two here and two down by the shelf, which read as stickers laid on the
        // screenshot rather than a toolbar. A glyph in a 48dp tap box is the same target with no furniture.
        KScreenHeader(stringResource(R.string.tab_library), Modifier.padding(top = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                // Selection used to start only on a long press, which nothing on screen announced. Same mode,
                // now with a door: the bar opens empty and asks for a book, so the next tap is not a guess.
                if (books.isNotEmpty() && !selecting) {
                    KIconButton(
                        Icons.Default.Checklist, stringResource(R.string.s_select_books),
                        { selecting = true; actions = null },
                    )
                }
                KIconButton(Icons.Default.Search, stringResource(R.string.s_search_library), { searching = !searching; if (!searching) query = "" })
                // Add moved up here from the shelf row: importing a book is a screen-level action, not a property
                // of the list under it, and the shelf row now holds only what describes that list (count, sort,
                // view mode).
                KIconButton(Icons.Default.Add, stringResource(R.string.s_add_books), onAdd)
            }
        }
        if (searching) KField(query, { query = it }, Modifier.padding(top = 12.dp), placeholder = stringResource(R.string.search_hint), leading = Icons.Default.Search)
        if (searching && query.isBlank() && cfg.recentSearches.isNotEmpty()) {
            Column(Modifier.padding(top = 10.dp)) {
                Text(
                    stringResource(R.string.s_recent_searches),
                    style = KType.small.copy(color = K.dim),
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cfg.recentSearches.forEach { r -> KChip(r, false, { query = r }) }
                }
            }
        }
        if (searching && (hits.isNotEmpty() || scanBusy)) {
            Column(Modifier.padding(top = 12.dp)) {
                Text(
                    if (scanBusy) stringResource(R.string.s_searching_books, scanned.first, scanned.second)
                    else pluralStringResource(R.plurals.s_hits_in_books, hits.size, hits.size),
                    style = KType.small.copy(color = K.dim), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                // Twelve is a glance, not an answer: a phrase that appears forty times in one book would fill the
                // shelf and hide the rest of the library, so the list says how many it is not showing.
                hits.take(12).forEach { h ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            onOpenAt(h.book, h.locator.toJSON().toString())
                            query = ""                  // cancels the scan; the reader needs the CPU
                        }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(h.book.title, style = KType.small.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(h.snippet, style = KType.small.copy(color = K.mut), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        // See `docs/adr/0021-filter-row.md`.
        val chips = listOf(
            Status.WANT to stringResource(R.string.s_want),
            Status.READING to stringResource(R.string.s_reading),
            Status.FINISHED to stringResource(R.string.s_finished),
        )
        val toggle = { s: Status -> status = if (status == s) null else s }
        // The backup nudge below still measures its own row.
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        // A shelf is a different axis, so it stays a chip of its own above the track rather than becoming a
        // fourth cell that would squeeze three words into quarters.
        if (shelf != null) KChip(shelf!!, true, { onShelf(null) }, Modifier.padding(top = 16.dp))
        KSegmented(
            chips.map { it.second },
            chips.indexOfFirst { it.first == status },
            { i -> if (i >= 0) toggle(chips[i].first) },
            Modifier.padding(top = if (shelf != null) 10.dp else 16.dp),
            counts = chips.map { statusCounts[it.first] ?: 0 },
        )
        // Collections are one tap away instead of two screens: the same chips the sheets use. This row only
        // exists once there is a collection to show: it used to be here always, holding nothing but two buttons
        // and 66dp of a phone screen.
        if (knownCols.isNotEmpty()) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Collections scroll sideways and the last one is cut by the edge of the row, which is the only
            // affordance needed: a chip with no right edge says there are more. It used to fade instead, over a
            // 28dp band painted in K.bg - on the app's wash that band is a black rectangle, and that rectangle is
            // the "random black mark" reported off a phone screenshot. Removing the paint removes the mark; a
            // mask that faded the chips themselves could not be checked here (the shot renderer ignores DstIn),
            // and an edge fade nobody can look at is how the paint got shipped in the first place.
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(knownCols.size, key = { knownCols[it] }) { i ->
                    val name = knownCols[i]
                    KChip(name, shelf == name, { onShelf(if (shelf == name) null else name) })
                }
            }

        }
        // A backup is the one chore that costs you your notes if you skip it for long enough.
        val quiet = maxOf(shelves.lastBackup, shelves.lastNudge)
        if (books.isNotEmpty() && System.currentTimeMillis() - quiet > 30L * 24 * 60 * 60 * 1000) {
            // One line, not a card: this used to be a heading, two lines of explanation and two buttons, about
            // 190dp of the first screen for a chore nobody came here to do.
            // The sentence and the button compete for one line. "No backup in a while" wrapped to an orphan
            // "while" on a 360dp phone, with the button still holding two words - so the button is what
            // yields, measured here rather than discovered by the row wrapping. Same trade as the status
            // chips: below 1.5x type the control keeps its words while they fit, and never at their expense.
            val nudgeW = measurer.measure(AnnotatedString(stringResource(R.string.s_backup_nudge)), KType.small, density = density).size.width
            val nowW = measurer.measure(
                AnnotatedString(stringResource(R.string.s_back_up_now)),
                KType.button.copy(fontSize = 14.sp), density = density,
            ).size.width + with(density) { 20.dp.roundToPx() }
            // icon 18 + 10 gap, close 48, 8 between the link and the close.
            val fixed = with(density) { 84.dp.roundToPx() }
            // maxWidth, not the screen width: the shot renderer draws into a canvas the configuration does
            // not know about, so a rule measured off the screen disagreed with the width it was drawn into.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            val words = !bigType && with(density) { maxWidth.toPx() } - fixed - nowW >= nudgeW
            // A row, not a card, and a text link, not a filled pill. As a card with a mint CTA it was the
            // loudest object on the first screen - above every book, on a screen nobody opened in order to
            // back up. The sentence still says what is wrong and the link still says what fixes it; the
            // accent is now spent on the one thing in the row that can be pressed.
            Column(Modifier.fillMaxWidth().padding(top = 14.dp, start = 4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudOff, null, tint = K.amber, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(R.string.s_backup_nudge), style = KType.small,
                        modifier = Modifier.padding(start = 10.dp).weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    if (words) {
                        Box(
                            Modifier.height(48.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBackup),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.s_back_up_now),
                                style = KType.button.copy(fontSize = 14.sp), color = A.accent,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                        }
                    }
                    KIconButton(Icons.Default.Close, stringResource(R.string.s_later), {
                        store.saveSettings { it.copy(lastNudge = System.currentTimeMillis()) }
                    })
                }
                // When the words do not fit beside the sentence the action goes under it, still in words.
                // Degrading to a bare upload glyph left the only way to act on the row unnamed - a cloud with
                // an arrow means backup to whoever already knows, and something else to everyone else.
                if (!words) {
                    Box(
                        Modifier.padding(start = 28.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onBackup),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            stringResource(R.string.s_back_up_now),
                            style = KType.button.copy(fontSize = 15.sp), color = A.accent,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                }
            }
            }
        }
        if (cfg.resumeCard && resumeBook != null && !filtering) ResumeCard(resumeBook!!, store, actions_, cfg.readingWpm)
        if (recent.isNotEmpty() && !filtering) ContinueShelf(recent, store, actions_)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp, start = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            // weight(1f): with the two icon buttons now on this row the count and the sort label ran together
            // into "3 books Recently read".
            // The count is the way into the reading record: it is the one line on the screen that is already
            // about the same thing, and a fourth circle in the header was a button whose subject you had to
            // guess. The glyph says the number opens. Always here, even before the first week of reading, so
            // the door does not appear one day and not the next.
            Row(
                Modifier.weight(1f).heightIn(min = Dim.tap.dp).clickable(role = Role.Button) {
                    haptics.tick(); statsOpen = true
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    pluralStringResource(R.plurals.books_count, shown.size, shown.size),
                    style = KType.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                    // fill = false: the glyph then follows the words instead of sitting at the far right of
                    // the cell, where it read as a prefix to the sort label beside it.
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    Icons.Default.Insights, stringResource(R.string.s_your_reading),
                    tint = K.dim, modifier = Modifier.padding(start = 6.dp).size(16.dp),
                )
            }
            // A Box stacks its children: the reverse arrow is a sibling of the menu anchor, not inside it,
            // or it would overlay the sort label.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Row(Modifier.heightIn(min = 48.dp).clickable { sortMenu = true }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (bigType) Icon(Icons.Default.Sort, stringResource(sort.label), tint = K.mut)
                        else {
                            Text(stringResource(sort.label), color = K.mut, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Icon(Icons.Default.ArrowDropDown, null, tint = K.mut)
                        }
                    }
                    // Reverse used to be its own 48dp button, which left no room at 360dp for the count to be
                    // told in words ("3 bo..."). It is the last line of this menu now, which is where sorting
                    // already lives, and one whole control of width went back to the row.
                    val sortItems = SortBy.entries.map { stringResource(it.label) to (it == sort) } +
                        (stringResource(R.string.s_reverse_sort) to sortFlipped)
                    KMenu(sortMenu, { sortMenu = false }, sortItems) {
                        if (it < SortBy.entries.size) {
                            sort = SortBy.entries[it]
                            store.saveSettings { c -> c.copy(sort = sort.name, sortFlipped = sortFlipped) }
                        } else {
                            sortFlipped = !sortFlipped
                            store.saveSettings { c -> c.copy(sortFlipped = sortFlipped) }
                        }
                    }
                }
                // The view-mode toggle stays in the row it describes - it is about the list, not the library - but
                // as a glyph in the muted tint rather than a circle: it is the third-most-used control on the
                // screen and it was wearing the same 44dp disc as search and add.
                KIconButton(
                    if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    stringResource(if (grid) R.string.s_switch_to_list else R.string.s_switch_to_grid),
                    { grid = !grid; store.saveSettings { it.copy(grid = grid) } },
                    tint = K.mut,
                )
            }
        }
    }

    // Every sheet this screen opens is drawn in this window, not in a Dialog: a Dialog is its own window, and a
    // shader inside one cannot see the shelf it is supposed to bend. Below Android 13 (no AGSL) or in the Solid
    // style there is no shader at all, so the dialog sheets stay exactly as they were.
    val lensed = cfg.glass && lensAvailable()
    // The tab bar lives under this screen; a sheet here covers the window, so the bar stands down while it is up.
    val lensSheetFlag = LocalLensSheetOpen.current
    // The host holds one pane, and every route in this screen closes the others as it opens: so which sheet is
    // open is simply which slot is non-null, and one `when` decides it.
    val anySheet = details != null || actions != null || editing != null || quickAdd != null ||
        bulkTo || bulkTag || problem != null || statsOpen
    SideEffect { lensSheetFlag.value = lensed && anySheet }
    DisposableEffect(Unit) { onDispose { lensSheetFlag.value = false } }
    val detailBook = details?.let { b -> books.firstOrNull { it.id == b.id } ?: b }
    // Hoisted: stringResource cannot be called from an onClick lambda.
    val removedToast = stringResource(R.string.s_removed_the_file_itself_was_not_touched)
    val finishedCount = books.count { it.status == Status.FINISHED }
    // Read into locals first: `problem` and `actions` are delegated properties, and Kotlin will not smart-cast
    // those to non-null no matter where the null check sits.
    val openProblem = problem
    val openActions = actions
    val openEdit = editing
    val openQuick = quickAdd
    val openDetail = detailBook
    val sheetTitle: String? = when {
        openProblem != null -> if (openProblem.missing) stringResource(R.string.missing_file) else stringResource(R.string.bad_file_title)
        openDetail != null -> stringResource(R.string.s_about_this_book)
        openActions != null -> openActions.title
        openEdit != null -> stringResource(R.string.s_edit_details)
        openQuick != null -> stringResource(R.string.tab_collections)
        bulkTo -> stringResource(R.string.s_add_to_collection)
        bulkTag -> stringResource(R.string.s_group_tags)
        statsOpen -> stringResource(R.string.s_your_reading)
        else -> null
    }
    // The author under the title: two editions of one book used to open the same sheet with the same word on top.
    val sheetSubtitle: String? = openActions?.author?.takeIf { it.isNotBlank() }
    val dismissSheet: () -> Unit = {
        when {
            problem != null -> problem = null
            detailBook != null -> details = null
            actions != null -> actions = null
            editing != null -> editing = null
            quickAdd != null -> quickAdd = null
            bulkTo -> bulkTo = false
            bulkTag -> bulkTag = false
            statsOpen -> statsOpen = false
        }
    }
    // Typed here, not at the call: the slot is a composable receiver lambda and Kotlin needs the expected type
    // before it can see that. Each body is its own composable so this stays a list of choices, not a wall of UI.
    val sheetSlot: (@Composable ColumnScope.() -> Unit)? = if (!lensed) null else when {
        openProblem != null -> ({
            ProblemBody(
                openProblem,
                onKeep = { problem = null },
                onRemove = { store.remove(openProblem.id); problem = null; toast.show(removedToast) },
            )
        })
        detailBook != null -> ({
            BookDetailBody(
                book = detailBook, store = store, library = library,
                onClose = { details = null },
                onOpen = { details = null; currentOpen(detailBook) },
                onReadAgain = { details = null; onReadAgain(detailBook) },
                onEdit = { details = null; editing = detailBook },
                onRemove = { store.remove(detailBook.id); details = null; toast.show(removedToast) },
            )
        })
        openActions != null -> ({
            BookActionsBody(
                b = openActions,
                onDetails = { details = openActions; actions = null },
                onEdit = { editing = openActions; actions = null },
                onQuickAdd = { quickAdd = openActions; actions = null },
                onSelect = { selecting = true; picked = setOf(openActions.id); actions = null },
                onProblem = { problem = openActions; actions = null },
                onToggleStatus = {
                    store.update(openActions.id) { it.copy(status = if (it.status == Status.FINISHED) Status.READING else Status.FINISHED) }
                    actions = null
                },
                // Asked, not done. This row sat a thumb's width from "Details" and deleted the record, the
                // cover and the cached positions on one tap, while the same removal in Details asked first.
                onRemove = { confirmRemove = openActions },
            )
        })
        openEdit != null -> ({ EditBookContent(openEdit, store) { editing = null } })
        openQuick != null -> {
            // Read the live record, so the chips follow the store instead of the copy the sheet opened with.
            val cur = books.firstOrNull { it.id == openQuick.id } ?: openQuick
            ({ QuickAddBody(cur, knownCols) { name ->
                store.update(cur.id) { b -> b.copy(collections = if (name in b.collections) b.collections - name else (b.collections + name).distinct()) }
            } })
        }
        bulkTo -> ({ BulkSheetBody(picked.size, knownCols, emptySet()) { name ->
            val n = picked.size
            picked.forEach { id -> store.update(id) { b -> b.copy(collections = (b.collections + name).distinct()) } }
            toast.show(ctx.resources.getQuantityString(R.plurals.books_added_to, n, n, name))
            bulkTo = false; selecting = false; picked = emptySet()
        } })
        bulkTag -> ({ BulkSheetBody(picked.size, knownTags, emptySet(), stringResource(R.string.s_no_tags_yet)) { t ->
            val n = picked.size
            picked.forEach { id -> store.update(id) { b -> b.copy(tags = (b.tags + t).distinct()) } }
            toast.show(ctx.resources.getQuantityString(R.plurals.books_added_to, n, n, t))
            bulkTag = false; selecting = false; picked = emptySet()
        } })
        statsOpen -> ({ StatsContent(stats, finishedCount, cfg.dailyGoal) { g -> store.saveSettings { it.copy(dailyGoal = g) } } })
        else -> null
    }
    confirmRemove?.let { b ->
        KConfirm(
            title = stringResource(R.string.s_remove_from_library),
            body = stringResource(R.string.s_remove_from_library_body),
            confirm = stringResource(R.string.s_remove),
            onConfirm = {
                confirmRemove = null
                actions = null; details = null; problem = null
                store.remove(b.id)
                toast.show(removedToast)
            },
            onDismiss = { confirmRemove = null },
        )
    }
    LensedSheetHost(
        flow = cfg.glassFlow,
        title = sheetTitle,
        subtitle = sheetSubtitle,
        onDismiss = dismissSheet,
        sheet = sheetSlot,
    ) {
    // The wash is painted by the shell *behind* this screen, and a shader can only sample its own layer - so
    // inside the lens the backdrop would be transparent, and the sheet would bend nothing but black. Painting
    // the same wash here (same strength the shell uses for this style) gives the lens a real backdrop to bend.
    Box(Modifier.fillMaxSize().then(if (lensed) Modifier.ambientWash(1f) else Modifier)) {
        // Hoisted so the shell's status-bar strip can tell when something has gone under it: the strip lives in
        // the shell (it cannot sample its own source from in here) and this is the only thing it listens to.
        val gridState = rememberLazyGridState()
        val listState = rememberLazyListState()
        val topScrim = LocalTopScrim.current
        val topPad = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
        val scrolled = if (grid) (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 4)
                       else (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 4)
        LaunchedEffect(scrolled) { topScrim.floatValue = if (scrolled) 1f else 0f }

        if (books.isEmpty() && !loaded) {
            Column(Modifier.fillMaxSize().statusBarsPadding().testTag("library-skeleton")) {
                KScreenHeader(stringResource(R.string.tab_library), Modifier.padding(start = Dim.screenPad.dp, end = Dim.screenPad.dp, top = 16.dp))
                if (grid) LazyVerticalGrid(
                    GridCells.Adaptive((96 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Dim.screenPad.dp, end = Dim.screenPad.dp, bottom = 24.dp + LocalBarInset.current),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(9) { SkeletonBookCell() }
                } else LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Dim.screenPad.dp, end = Dim.screenPad.dp, bottom = 24.dp + LocalBarInset.current),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(6) { SkeletonBookRow() }
                }
            }
        } else if (books.isEmpty()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = Dim.screenPad.dp)) {
                // Same bare title as the loaded library. The mark used to sit here too, so the one screen where
                // nobody has anything to read opened with the app's identity twice - a 30dp glyph beside the
                // title and a 64dp one 56dp under it.
                KScreenHeader(stringResource(R.string.tab_library), Modifier.padding(top = 16.dp))
                Column(Modifier.fillMaxWidth().padding(top = 56.dp, start = 12.dp, end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CairnMark(size = 64)
                    Text(stringResource(R.string.empty_title), style = KType.h2.copy(fontSize = 24.sp))
                    Text(stringResource(R.string.s_add_a_folder_to_watch_or_open_an_epub_fi), style = KType.body.copy(color = K.mut), modifier = Modifier.widthIn(max = 280.dp))
                    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        KButton(stringResource(R.string.add_folder), onPickFolder, icon = Icons.Default.Folder)
                        // One filled action, one way out. Two 50dp filled buttons stacked is no ranking: the
                        // second is a link because it is the less likely of the two, and a link costs the eye
                        // nothing when it is not the one being looked for.
                        Row(
                            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(Dim.radiusBtn.dp))
                                .clickable(onClick = onPickBook),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Description, null, tint = A.accent, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.s_open_a_file),
                                style = KType.button.copy(fontSize = 15.sp), color = A.accent,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        } else if (grid) {
            // Adaptive, not fixed: three columns on a phone, more on a tablet, and the cell never gets
            // narrower than a readable width when the font scale grows.
            LazyVerticalGrid(GridCells.Adaptive((96 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp), Modifier.fillMaxSize().imePadding().testTag("library-grid"), contentPadding = PaddingValues(start = Dim.screenPad.dp, end = Dim.screenPad.dp, top = topPad + if (selecting) 56.dp else 0.dp, bottom = 24.dp + LocalBarInset.current),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(20.dp), state = gridState) {
                item(span = { GridItemSpan(maxLineSpan) }) { Header() }
                if (shown.isEmpty() && filtering) item(span = { GridItemSpan(maxLineSpan) }) { NoMatches { query = ""; status = null; onShelf(null) } }
                items(shown, key = { it.id }, contentType = { CT_GRID }) { b -> GridBookCell(b, store, actions_, b.id in picked) }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().imePadding().testTag("library-grid"), contentPadding = PaddingValues(start = Dim.screenPad.dp, end = Dim.screenPad.dp, top = topPad + if (selecting) 56.dp else 0.dp, bottom = 24.dp + LocalBarInset.current), verticalArrangement = Arrangement.spacedBy(6.dp), state = listState) {
                item { Header() }
                if (shown.isEmpty() && filtering) item { NoMatches { query = ""; status = null; onShelf(null) } }
                items(shown, key = { it.id }, contentType = { CT_LIST }) { b -> ListBookRow(b, store, actions_, b.id in picked) }
            }
        }

        // Pinned over the books so the action is always reachable while picking.
        if (selecting) {
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().background(K.surf).statusBarsPadding().padding(horizontal = Dim.screenPad.dp, vertical = 6.dp),
            ) {
                // The count gets its own line: beside five 48dp icons it had ~40dp and read as "3 s" before Delete.
                Text(
                    if (picked.isEmpty()) stringResource(R.string.s_tap_books_to_pick)
                    else pluralStringResource(R.plurals.selected_count, picked.size, picked.size),
                    style = KType.body.copy(fontWeight = if (picked.isEmpty()) FontWeight.Normal else FontWeight.Bold, color = if (picked.isEmpty()) K.mut else K.txt),
                    maxLines = 1,
                )
                // Five actions on zero books are five buttons that do nothing; they appear with the first pick.
                if (picked.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Picking several books is only worth it if the bar can also finish or remove them.
                KIconButton(Icons.Default.CheckCircle, stringResource(R.string.s_mark_as_finished), {
                    val n = picked.size
                    picked.forEach { id -> store.update(id) { it.copy(status = Status.FINISHED) } }
                    toast.show(ctx.resources.getQuantityString(R.plurals.books_marked_finished, n, n))
                    selecting = false; picked = emptySet()
                }, tint = A.accent)
                // Icons, not labelled buttons: with the label the row overflowed and "Cancel" wrapped to 25dp.
                KIconButton(Icons.Default.Sell, stringResource(R.string.s_group_tags), { bulkTag = true }, tint = A.accent)
                KIconButton(Icons.Default.BookmarkAdd, stringResource(R.string.s_add_to_collection), { bulkTo = true }, tint = A.accent)
                KIconButton(Icons.Default.Delete, stringResource(R.string.s_remove_from_library), { confirmBulkRemove = true }, tint = K.danger)
                // An X, not a labelled Cancel: at 360dp the label left the count 16dp wide and it stacked vertically.
                KIconButton(Icons.Default.Close, stringResource(R.string.s_cancel), { selecting = false; picked = emptySet() })
                }
            }
        }
    }
    BackHandler(selecting) { selecting = false; picked = emptySet() }

    // Below Android 13, or in the Solid style, the sheets are the dialogs they have always been.
    if (!lensed) {
    problem?.let { b ->
        KSheet({ problem = null }, if (b.missing) stringResource(R.string.missing_file) else stringResource(R.string.bad_file_title)) {
            Text(if (b.missing) stringResource(R.string.s_the_file_was_moved_or_deleted_your_place)
                 else stringResource(R.string.s_bad_file_damaged), style = KType.body.copy(color = K.mut))
            Column(Modifier.padding(top = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KButton(stringResource(R.string.s_keep_it), { problem = null })
                KButton(stringResource(R.string.s_remove_from_library), { store.remove(b.id); problem = null; toast.show(removedToast) }, style = KButtonStyle.Danger)
            }
        }
    }
    actions?.let { b ->
        KSheet({ actions = null }, b.title) {
            if (b.missing || b.broken) KAction(
                stringResource(if (b.missing) R.string.s_list_file_missing else R.string.s_list_broken),
                Icons.Default.Warning, { problem = b; actions = null }, divider = false,
            )
            KAction(stringResource(R.string.s_details), Icons.Default.Info, { details = b; actions = null }, divider = b.missing || b.broken)
            KAction(stringResource(R.string.s_edit_details_collections_and_tags), Icons.Default.Edit, { editing = b; actions = null })
            // One tap to file a book, instead of entering selection mode for a single book.
            KAction(stringResource(R.string.s_add_to_a_collection), Icons.Default.BookmarkAdd, { quickAdd = b; actions = null })
            KAction(stringResource(R.string.s_select_several_books), Icons.Default.LibraryAdd, { selecting = true; picked = setOf(b.id); actions = null })
            KAction(if (b.status == Status.FINISHED) stringResource(R.string.s_mark_as_reading) else stringResource(R.string.s_mark_as_finished), Icons.Default.CheckCircle,
                { store.update(b.id) { it.copy(status = if (it.status == Status.FINISHED) Status.READING else Status.FINISHED) }; actions = null })
            KAction(stringResource(R.string.s_remove_from_library), Icons.Default.Delete, { confirmRemove = b }, danger = true)
        }
    }
    if (confirmBulkRemove) {
        val n = picked.size
        KConfirm(
            title = stringResource(R.string.s_remove_from_library),
            body = pluralStringResource(R.plurals.books_removed, n, n),
            confirm = stringResource(R.string.s_remove),
            onConfirm = {
                picked.forEach { id -> store.remove(id) }
                confirmBulkRemove = false; selecting = false; picked = emptySet(); toast.show(removedToast)
            },
            onDismiss = { confirmBulkRemove = false },
        )
    }
    if (bulkTo) KSheet({ bulkTo = false }, stringResource(R.string.s_add_to_collection)) {
        Text(pluralStringResource(R.plurals.books_picked, picked.size, picked.size), style = KType.small, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
        NameChips(knownCols, emptySet()) { name ->
            val n = picked.size
            picked.forEach { id -> store.update(id) { b -> b.copy(collections = (b.collections + name).distinct()) } }
            toast.show(ctx.resources.getQuantityString(R.plurals.books_added_to, n, n, name))
            bulkTo = false; selecting = false; picked = emptySet()
        }
        Spacer(Modifier.height(16.dp))
    }
    if (bulkTag) KSheet({ bulkTag = false }, stringResource(R.string.s_group_tags)) {
        Text(pluralStringResource(R.plurals.books_picked, picked.size, picked.size), style = KType.small, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
        NameChips(knownTags, emptySet(), stringResource(R.string.s_no_tags_yet)) { t ->
            val n = picked.size
            picked.forEach { id -> store.update(id) { b -> b.copy(tags = (b.tags + t).distinct()) } }
            toast.show(ctx.resources.getQuantityString(R.plurals.books_added_to, n, n, t))
            bulkTag = false; selecting = false; picked = emptySet()
        }
        Spacer(Modifier.height(16.dp))
    }
    quickAdd?.let { opened ->
        // Read the live record, so the chips follow the store instead of the copy the sheet opened with.
        val cur = books.firstOrNull { it.id == opened.id } ?: opened
        KSheet({ quickAdd = null }, stringResource(R.string.tab_collections)) {
            Text(stringResource(R.string.s_tap_a_collection_to_put_this_book_in_it), style = KType.small, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
            NameChips(knownCols, cur.collections.toSet()) { name ->
                store.update(cur.id) { b -> b.copy(collections = if (name in b.collections) b.collections - name else (b.collections + name).distinct()) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    editing?.let { EditBookSheet(it, store) { editing = null } }
    if (!lensed) details?.let { opened ->
        // The live record, so the sheet follows a status change made inside it or behind it.
        val cur = books.firstOrNull { it.id == opened.id } ?: opened
        BookDetailSheet(
            book = cur, store = store, library = library,
            onClose = { details = null },
            onOpen = { details = null; currentOpen(cur) },
            onReadAgain = { details = null; onReadAgain(cur) },
            onEdit = { details = null; editing = cur },
            onRemove = { store.remove(cur.id); details = null; toast.show(removedToast) },
        )
    }
    if (statsOpen) {
        // The recorded finishes, plus any book whose status says finished but was never recorded (it
        // reached the end before the record existed). Union, so the count never goes backwards.
        val finished = (books.filter { it.status == Status.FINISHED }.map { it.id }.toSet() + stats.finished).size
        StatsSheet(stats, finished, cfg.dailyGoal, { g -> store.saveSettings { it.copy(dailyGoal = g) } }) { statsOpen = false }
    }
    }
    }
}

@Composable
private fun SkeletonBookCell() {
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 8.dp))
                .background(K.surf),
        )
        Box(Modifier.padding(top = 9.dp).fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(K.line))
        Box(Modifier.padding(top = 5.dp).fillMaxWidth(0.55f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(K.line))
    }
}

@Composable
private fun SkeletonBookRow() {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(46.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp)).background(K.surf))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(0.7f).height(15.dp).clip(RoundedCornerShape(4.dp)).background(K.line))
            Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.4f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(K.line))
        }
    }
}

/** Shown when a filter or a search leaves nothing: a blank grid with "0 books" above it reads as a bug. */
@Composable
private fun NoMatches(onClear: () -> Unit) =
    Column(
        Modifier.fillMaxWidth().padding(top = 40.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.s_no_books_match), style = KType.h2)
        Text(stringResource(R.string.s_try_another_search_or_clear_the_filters), style = KType.body.copy(color = K.mut))
        KButton(stringResource(R.string.s_clear_filters), onClear, style = KButtonStyle.Secondary, small = true)
    }


/** The chapter the saved locator names, or null: a book opened before titles were kept has none. */
private fun locatorTitle(locator: String?): String? =
    locator?.let { runCatching { org.json.JSONObject(it).optString("title").takeIf { t -> t.isNotBlank() } }.getOrNull() }

/**
 * Where the book was left, named: the chapter when the locator carries one, else the percentage, else
 * nothing. A label that says only "continue" asks the reader to remember what they were in; this one
 * answers before the tap.
 */
private fun resumeWhere(b: Book): String? {
    val pct = (b.progress.coerceIn(0f, 1f) * 100).roundToInt()
    return locatorTitle(b.locator) ?: pct.takeIf { it > 0 }?.let { "$it%" }
}

/** "42% · 2 h 10 min left", from the book's own word count at the reader's pace; the percent alone when unmeasured. */
@Composable
private fun resumeProgressLine(b: Book, wpm: Int): String {
    val pct = (b.progress.coerceIn(0f, 1f) * 100).roundToInt()
    val minutes = app.kairn.ui.ReaderLogic.minutesLeftInBook(b.words, b.progress, wpm) ?: return "$pct%"
    val left = when {
        minutes <= 0 -> stringResource(R.string.time_left_under_a_min)
        minutes < 60 -> stringResource(R.string.time_left_mins, minutes)
        else -> stringResource(R.string.time_left_hours, minutes / 60, minutes % 60)
    }
    return "$pct% \u00b7 $left"
}

/**
 * The last book, at the top of the library, named where you left it: cover, title, the exact place and
 * when you were last in it, and the progress drawn as a bar instead of a number. The whole card is the
 * door back into the book at the saved page; the long press is the same About sheet every other cover
 * has. One book, on purpose: the shelf below is the list of the rest, and a card per book is the pile
 * of half-done things this one refuses to become.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ResumeCard(b: Book, store: Store, actions: LibActions, wpm: Int) {
    val cardInteraction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Dim.card.dp)
    val surface = if (glass) Modifier.glassSurface(shape) else Modifier.solidSurface(shape)
    Column(Modifier.padding(top = 18.dp)) {
        Row(
            surface.fillMaxWidth().pressFeedback(cardInteraction, pressedScale = 0.98f)
                .combinedClickable(
                    interactionSource = cardInteraction, indication = LocalIndication.current,
                    onClick = { actions.open(b) }, onLongClick = { actions.longPress(b) },
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 84dp wide, artwork hidden: at 64dp the generated cover's own title wrapped mid-word
            // ("Peregr/ine"), and a card whose picture is broken text cannot be the front door. The
            // colour still identifies the book; the words come from the column beside it.
            KCover(
                b, store.thumbFile(b.id).path, Modifier.width(84.dp).pressFeedback(cardInteraction, pressedScale = 0.96f),
                showBadge = false, fallbackPath = store.coverFile(b.id).path, compact = true,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    b.title, style = KType.title.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val where = resumeWhere(b)
                if (where != null) Text(
                    stringResource(R.string.s_resume_at, where),
                    style = KType.small.copy(color = A.accent, fontWeight = FontWeight.SemiBold),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    listOfNotNull(resumeProgressLine(b, wpm), b.lastRead.takeIf { it > 0 }?.let { lastReadLabel(it) }).joinToString(" \u00b7 "),
                    style = KType.small.copy(color = K.mut),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                // The progress drawn, not only printed: the bar is the place, and the line above is its name.
                Box(Modifier.fillMaxWidth().height(13.dp).padding(top = 8.dp)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)).background(K.txt.copy(alpha = 0.16f)))
                    Box(
                        Modifier.fillMaxWidth(b.progress.coerceIn(0f, 1f)).fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp)).background(A.accent),
                    )
                }
            }
        }
    }
}

/** The last few books read, newest first, with the same progress hairline the grid cells carry. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ContinueShelf(list: List<Book>, store: Store, actions: LibActions) {
    Column(Modifier.padding(top = 18.dp)) {
        Text(
            stringResource(R.string.continue_reading),
            color = A.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 2.dp, bottom = 10.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.id }) { b ->
                // A cover is the biggest tap target in the app: it sinks, and the title with it, so the whole
                // card answers as one piece instead of only the ripple of the cover.
                val cardInteraction = remember { MutableInteractionSource() }
                Column(
                    Modifier.width(94.dp).pressFeedback(cardInteraction, pressedScale = 0.96f)
                        // The biggest cover on the screen was the one with no long press: the sheet was a gesture
                        // away on every book in the grid and not on the one the shelf puts first.
                        .combinedClickable(interactionSource = cardInteraction, indication = LocalIndication.current, onClick = { actions.open(b) }, onLongClick = { actions.longPress(b) }),
                ) {
                    KCover(b, store.thumbFile(b.id).path, Modifier.fillMaxWidth(), showBadge = false, fallbackPath = store.coverFile(b.id).path)
                    // A fixed two-line title box: without it a one-line title pulls its progress bar up and the
                    // shelf's bars sit on four different baselines.
                    Box(Modifier.padding(top = 7.dp).height(36.dp)) {
                        Text(
                            b.title, style = KType.small.copy(fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // One bar, not two: the cover already carries the progress, so this line says the two
                    // things the bar cannot - how far in, and when it was last touched.
                    Text(
                        text = listOfNotNull(
                            "${(b.progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
                            b.lastRead.takeIf { it > 0 }?.let { lastReadLabel(it) },
                        ).joinToString(" · "),
                        style = KType.small.copy(color = K.dim),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** A book whose file is missing or damaged: the reader's place and notes survive whatever they choose. */
@Composable
private fun ProblemBody(b: Book, onKeep: () -> Unit, onRemove: () -> Unit) {
    Text(if (b.missing) stringResource(R.string.s_the_file_was_moved_or_deleted_your_place)
         else stringResource(R.string.s_bad_file_damaged), style = KType.body.copy(color = K.mut))
    Column(Modifier.padding(top = 16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KButton(stringResource(R.string.s_keep_it), onKeep)
        KButton(stringResource(R.string.s_remove_from_library), onRemove, style = KButtonStyle.Danger)
    }
}

/** The long-press menu for one book. Rows only: the sheet around them is the host's job. */
@Composable
private fun BookActionsBody(
    b: Book,
    onDetails: () -> Unit, onEdit: () -> Unit, onQuickAdd: () -> Unit,
    onSelect: () -> Unit, onToggleStatus: () -> Unit, onRemove: () -> Unit,
    /** Opens the keep-or-remove sheet; null when the caller has no such sheet to open. */
    onProblem: (() -> Unit)? = null,
) {
    // A book whose file is gone says so here, and the row opens the sheet that offers to keep it or let it go.
    // The warning was a small "!" on the cover, and the cover opened the book rather than the warning.
    val warn = onProblem != null && (b.missing || b.broken)
    if (warn) KAction(
        stringResource(if (b.missing) R.string.s_list_file_missing else R.string.s_list_broken),
        Icons.Default.Warning, onProblem!!, divider = false,
    )
    KAction(stringResource(R.string.s_details), Icons.Default.Info, onDetails, divider = warn)
    KAction(stringResource(R.string.s_edit_details_collections_and_tags), Icons.Default.Edit, onEdit)
    // One tap to file a book, instead of entering selection mode for a single book.
    KAction(stringResource(R.string.s_add_to_a_collection), Icons.Default.BookmarkAdd, onQuickAdd)
    KAction(stringResource(R.string.s_select_several_books), Icons.Default.LibraryAdd, onSelect)
    KAction(
        if (b.status == Status.FINISHED) stringResource(R.string.s_mark_as_reading) else stringResource(R.string.s_mark_as_finished),
        Icons.Default.CheckCircle, onToggleStatus,
    )
    KAction(stringResource(R.string.s_remove_from_library), Icons.Default.Delete, onRemove, danger = true)
}

/** Put one book into a collection: the chips are the whole sheet. */
@Composable
private fun QuickAddBody(cur: Book, cols: List<String>, onToggle: (String) -> Unit) {
    Text(stringResource(R.string.s_tap_a_collection_to_put_this_book_in_it), style = KType.small, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
    NameChips(cols, cur.collections.toSet()) { name -> onToggle(name) }
    Spacer(Modifier.height(16.dp))
}

/** The two selection sheets say the same thing: how many books, then the chips that file them. */
@Composable
private fun BulkSheetBody(picked: Int, names: List<String>, selected: Set<String>, emptyLabel: String? = null, onPick: (String) -> Unit) {
    Text(pluralStringResource(R.plurals.books_picked, picked, picked), style = KType.small, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
    if (emptyLabel != null) NameChips(names, selected, emptyLabel) { onPick(it) } else NameChips(names, selected) { onPick(it) }
    Spacer(Modifier.height(16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBookSheet(b: Book, store: Store, onDone: () -> Unit) =
    KSheet(onDone, stringResource(R.string.s_edit_details)) { EditBookContent(b, store, onDone) }

/**
 * The body, apart from its sheet, so it can be drawn without a Dialog - which is what the screenshot harness
 * needs and what every other sheet in the app already does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditBookContent(b: Book, store: Store, onDone: () -> Unit) {
    var title by remember { mutableStateOf(b.title) }
    var author by remember { mutableStateOf(b.author) }
    // A catalog hands over whatever its OPF says, and the shelf sorts by series: a wrong one is visible for
    // ever and there was no way to correct it.
    var series by remember { mutableStateOf(b.series.orEmpty()) }
    var seriesNo by remember { mutableStateOf(b.seriesIndex?.let { n -> if (n % 1.0 == 0.0) n.toInt().toString() else n.toString() }.orEmpty()) }
    var status by remember { mutableStateOf(b.status) }
    // Collections are picked from existing ones; a free-text field let a typo mint a near-identical shelf.
    var cols by remember { mutableStateOf(b.collections.toSet()) }
    var newCol by remember { mutableStateOf("") }
    var addingCol by remember { mutableStateOf(false) }
    // Tags stay free text: they are quick throwaway labels and a book can carry many.
    var tags by remember { mutableStateOf(b.tags.joinToString(", ")) }
    fun split(s: String) = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fun addCol() {
        val n = newCol.trim()
        if (n.isEmpty()) return
        store.saveSettings { s -> s.copy(shelves = (s.shelves + n).distinct()) }
        cols = cols + n; newCol = ""; addingCol = false
    }
    val opts = listOf(Status.NONE to R.string.s_status_none, Status.WANT to R.string.s_want, Status.READING to R.string.s_reading, Status.FINISHED to R.string.s_finished)
    val allBooks by store.books.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    // Everything that exists: shelves made on the Collections tab plus any a book arrived carrying.
    val known = remember(allBooks, settings.shelves, b.collections) { knownCollections(allBooks + b, settings.shelves) }
    // Existing tags as chips: typing them out again is how near-duplicates get made.
    val knownTags = remember(allBooks, settings.extraTags) { (settings.extraTags + allBooks.flatMap { it.tags }).distinct().sortedBy { it.lowercase() } }
    Column {
        KField(title, { title = it }, label = stringResource(R.string.s_title)); KField(author, { author = it }, label = stringResource(R.string.s_author))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(2f)) { KField(series, { series = it }, label = stringResource(R.string.s_series)) }
            Box(Modifier.weight(1f)) {
                KField(
                    seriesNo, { seriesNo = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                    label = stringResource(R.string.s_book_number), placeholder = "1",
                    keyboard = androidx.compose.ui.text.input.KeyboardType.Number,
                )
            }
        }
        Text(stringResource(R.string.s_status), style = KType.small.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp))
        KSegmented(opts.map { stringResource(it.second) }, opts.indexOfFirst { it.first == status }, { status = opts[it].first })
        Text(stringResource(R.string.tab_collections), style = KType.small.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp))
        NameChips(known, cols, stringResource(R.string.s_no_collections_here)) { name -> cols = if (name in cols) cols - name else cols + name }
        if (addingCol) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { KField(newCol, { newCol = it }, placeholder = stringResource(R.string.s_new_collection_name)) }
                KButton(stringResource(R.string.s_add), { addCol() }, small = true, enabled = newCol.isNotBlank())
            }
        } else KButton(stringResource(R.string.s_new_collection), { addingCol = true }, Modifier.padding(top = 10.dp), style = KButtonStyle.Secondary, small = true)
        if (knownTags.isNotEmpty()) {
            Text(stringResource(R.string.s_existing_tags), style = KType.small.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp))
            NameChips(knownTags, split(tags).toSet(), stringResource(R.string.s_no_tags_yet)) { t ->
                val cur = split(tags).toSet()
                tags = (if (t in cur) cur - t else cur + t).joinToString(", ")
            }
        }
        KField(tags, { tags = it }, label = stringResource(R.string.s_tags_comma_separated))
        Spacer(Modifier.height(16.dp))
        KButton(stringResource(R.string.s_save), {
            store.update(b.id) {
                val s = series.trim()
                it.copy(
                    title = title.ifBlank { b.title }, author = author, status = status,
                    collections = cols.sortedBy { c -> c.lowercase() }, tags = split(tags),
                    // No series means no number: an orphaned "3" would sort the book into a shelf of one.
                    series = s.ifBlank { null },
                    seriesIndex = if (s.isBlank()) null else seriesNo.toDoubleOrNull()?.takeIf { n -> n > 0 },
                )
            }
            onDone()
        })
    }
}

/** "Today", "Yesterday", "4d ago", then a date. Small and local: one shelf uses it. */
@Composable
private fun lastReadLabel(at: Long): String {
    val days = ((System.currentTimeMillis() - at) / 86_400_000L).toInt()
    return when {
        days <= 0 -> stringResource(R.string.s_today)
        days == 1 -> stringResource(R.string.s_yesterday)
        days < 7 -> stringResource(R.string.s_days_ago, days)
        else -> remember(at) { SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(at)) }
    }
}
