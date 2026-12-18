package app.kairn

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.data.Accent
import app.kairn.data.Ambient
import app.kairn.data.Book
import app.kairn.data.Mark
import app.kairn.data.ReaderPrefs
import app.kairn.data.ReadingStats
import app.kairn.data.Status
import app.kairn.data.Store
import app.kairn.data.ThemeId
import app.kairn.ui.NoteTarget
import app.kairn.ui.ReaderActions
import app.kairn.ui.ReaderScreen
import app.kairn.ui.ReaderUiState
import app.kairn.ui.kit.ToastState
import app.kairn.ui.theme.K
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.Manifest
import org.readium.r2.shared.publication.Metadata
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.util.data.EmptyContainer
import org.readium.r2.shared.util.logging.WarningLogger
import org.readium.r2.shared.util.logging.Warning
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import app.kairn.data.BookCast
import app.kairn.ui.TtsSheet
import app.kairn.ui.ContentsSheet
import app.kairn.ui.SearchSheet
import app.kairn.ui.screens.BackupScreen
import app.kairn.ui.screens.BackupUi
import app.kairn.ui.screens.CollectionsScreen
import app.kairn.ui.screens.EditBookContent
import app.kairn.ui.screens.CatalogScreen
import app.kairn.ui.screens.AnnotationsContent
import app.kairn.ui.DisplaySheet
import app.kairn.ui.screens.BookDetailContent
import app.kairn.ui.screens.OnboardingScreen
import app.kairn.ui.screens.AddBooksScreen
import app.kairn.ui.screens.LibraryScreen
import app.kairn.ui.screens.SettingsScreen
import app.kairn.ui.theme.Dim
import app.kairn.ui.screens.UpdateContent
import app.kairn.ui.screens.UpdateUi
import app.kairn.ui.screens.StatsContent
import app.kairn.ui.theme.KairnTheme
import app.kairn.ui.theme.glassSurface
import app.kairn.ui.theme.LocalAmbient
import app.kairn.ui.theme.LocalWash
import app.kairn.ui.theme.washFor
import app.kairn.ui.theme.ambientWash
import app.kairn.ui.theme.readerUi
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import app.kairn.ui.screens.ReadingDefaults
import app.kairn.data.CoverAccent
import app.kairn.ui.theme.Glass
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import app.kairn.ui.theme.KType

/**
 * The screenshot probe, kept instead of rewritten.
 *
 * Four probes were written from scratch and thrown away in one afternoon; the boilerplate below was retyped
 * every time. It lives here now, skipped in the ordinary suite and the CI gate (so nothing writes PNGs on a
 * build machine) and run only when asked:
 *
 *     KAIRN_SHOTS=1 ./gradlew :app:testDebugUnitTest --tests "app.kairn.Shots"
 *
 * Then read a picture with `vision_analyze` before believing an assertion about how something looks. Sizes are
 * in PIXELS against a fixed density (`xhdpi` = 2), so 822 is a 411 dp phone and 720 a 360 dp one — render the
 * narrow one when the question is crowding.
 *
 * When `ReaderActions` gains a method this stub stops compiling. That is the point: a stale fake keeps
 * working from an old class file and reports green, so nothing here is allowed to be silently absent. If a run
 * ever says a shot is missing, force the compile:
 *
 *     ./gradlew :app:compileDebugUnitTestKotlin --rerun-tasks
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Shots {

    @Before fun only_on_request() {
        assumeTrue("set KAIRN_SHOTS=1 to draw the screens", System.getenv("KAIRN_SHOTS") != null)
    }

    private fun store(books: Boolean): Store {
        val st = Store.forTesting(Files.createTempDirectory("kairn-shots").toFile())
        runBlocking { st.load() }
        if (books) {
            st.put(Book("b1", "The Peregrine", "J. A. Baker", "file:///peregrine.epub", status = Status.READING, progress = 0.42f))
            st.put(Book("b2", "Anna Karenina", "Leo Tolstoy", "file:///ak.epub", status = Status.FINISHED, progress = 1f))
            st.put(Book("b3", "Solenoid", "Mircea Cărtărescu", "file:///sol.epub", progress = 0.1f))
        }
        return st
    }

    /** Books that carry collections, for the row under the status chips: one (nothing to scroll) and five. */
    private fun storeCols(count: Int): Store {
        val st = Store.forTesting(Files.createTempDirectory("kairn-shots").toFile())
        runBlocking { st.load() }
        val names = listOf("Shadow Slave", "Book club", "Reread slowly", "Night shift", "Borrowed")
        st.put(Book("b1", "Shadow Slave Vol. 9", "Guiltythree", "file:///ss9.epub", status = Status.READING, progress = 0.05f, collections = listOf(names[0])))
        st.put(Book("b2", "Anna Karenina", "Leo Tolstoy", "file:///ak.epub", status = Status.FINISHED, progress = 1f, collections = listOf(names[0])))
        st.put(Book("b3", "Solenoid", "Mircea Cărtărescu", "file:///sol.epub", progress = 0.1f))
        for (i in 0 until count) st.put(Book("c$i", "Book ${i + 1}", "Author", "file:///c$i.epub", collections = listOf(names[i % names.size])))
        return st
    }

    private fun shoot(
        name: String, width: Int = 822, height: Int = 1782, fontScale: Float = 1f,
        accent: Accent = Accent.MINT,
        ambient: Ambient = Ambient.MINT,
    // Only for Accent.MATCH or Ambient.MATCH: the colour the cover being shown would give the app.
    coverAccent: Int? = null,
        washStrength: Float = 1f, washHue: Int = 168,
        content: @Composable () -> Unit,
    ) {
        // Large type is a setting a reader with tired eyes turns on, and it had never been drawn: every label
        // in the app is sized in sp, so 1.3 is where chips, captions and sheet bodies start to collide.
        RuntimeEnvironment.setFontScale(fontScale)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setTheme(android.R.style.Theme_Material_NoActionBar)
        activity.setContent {
            KairnTheme(
                // KAIRN_SHOT_SOLID=1 shoots the same screens in the Solid style. Every chrome change has to be
                // looked at both ways (the two modes share the wash and nothing else), and a review copy that
                // only ever renders Glass cannot show what Solid did.
                glass = System.getenv("KAIRN_SHOT_SOLID") != "1", ambient = ambient, accent = accent, coverAccent = coverAccent,
                washStrength = washStrength, washHue = washHue,
            ) {
                // The shell paints K.bg behind every screen; a shot that skipped it drew the app's near-white
                // text (K.txt is #EEF1F3) onto the harness's own white canvas. The Library and Settings titles
                // measured 1.36:1 in the resulting files and read as missing, which is a defect in the review
                // copy, not in the app. One fill, and a shot is the screen.
                //
                // And the fill is the shell's actual backdrop, not flat K.bg. The app paints an ambient wash
                // over the base; the harness painted only the base, which is why the library's 28dp fade band
                // - a rectangle of flat K.bg - could never show up in a review copy. It showed up on a phone.
                Box(Modifier.fillMaxSize().ambientWash()) { content() }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        val view: View = activity.window.decorView
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val out = File(Shot.dir, "$name.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("shot ${out.absolutePath} ${out.length()} bytes")
        assertTrue("nothing was drawn to $name", out.length() > 2000)
    }

    // A publication good enough to draw a table of contents: the reader's sheets only need manifest links,
    // and building a real EPUB on disk to look at a list of chapters is not worth the ten seconds.
    // A publication good enough to draw a table of contents: the reader's sheets only read manifest links,
    // and building a real EPUB on disk to look at a list of chapters is not worth the ten seconds.
    // Readium 3.0: Link takes `href`, Manifest takes everything by name, and the builder insists on a
    // container - an empty one is enough for a manifest that will never be opened.
    // A publication good enough to draw a table of contents: the reader's sheets only read manifest links,
    // and building a real EPUB on disk to look at a list of chapters is not worth the ten seconds.
    //
    // Parsed from the manifest JSON rather than built from Readium's constructors: Metadata in 3.0 takes a
    // LocalizedString for its title and two dozen defaulted arguments, and none of that matters to a list of
    // chapter names.
    private val manifestWarnings = mutableListOf<String>()
    private var pubError: String? = null

    private fun shelfPub(): Publication? = runCatching {
        val chapters = listOf("The House" to "ch1.xhtml", "The Valley" to "ch2.xhtml", "The Eyrie" to "ch3.xhtml")
        // Robolectric's org.json is the AOSP one, which has no put(String, Collection) and no
        // JSONArray(Collection) - both throw NoSuchMethodError at runtime, not at compile time.
        fun array(vararg items: JSONObject) = JSONArray().also { a -> items.forEach { a.put(it) } }
        fun links() = chapters.map { (t, h) ->
            JSONObject().put("href", h).put("type", "application/xhtml+xml").put("title", t)
        }.toTypedArray()
        val json = JSONObject()
            .put("metadata", JSONObject().put("identifier", "urn:kairn:shots").put("title", "The Peregrine").put("language", "en"))
            .put("links", array(JSONObject().put("rel", "self").put("href", "http://example.com/book.epub")))
            .put("readingOrder", array(*links()))
            .put("toc", array(*links()))
        manifestWarnings.clear()
        val manifest = Manifest.fromJSON(json, object : WarningLogger {
            override fun log(warning: Warning) { manifestWarnings += warning.toString() }
        })
        Publication.Builder(manifest = manifest!!, container = EmptyContainer()).build()
    }.onFailure { pubError = it.toString() }.getOrNull()

    private fun hit(before: String, highlight: String, after: String) =
        Locator(Url("ch2.xhtml")!!, MediaType.XHTML, null,
            Locator.Locations(progression = 0.31), Locator.Text(before = before, highlight = highlight, after = after))

    @Test fun sheet_contents() = shoot("sheet-contents", 822, 980) {
        val pub = shelfPub()
        // A shot that silently falls back to "this book has no table of contents" proves nothing; say so,
        // with whatever the parser complained about.
        assertTrue("no toc; error=${pubError} parser said: ${manifestWarnings.joinToString()}", (pub?.tableOfContents?.size ?: 0) > 0)
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) { ContentsSheet(pub, "ch2.xhtml", {}) }
    }

    @Test fun sheet_search() = shoot("sheet-search", 822, 1200) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
            SearchSheet(
                results = listOf(
                    hit("the wind came off the", "salt marsh", "and the bird held"),
                    hit("he had watched the", "peregrine", "for three winters"),
                    hit("nothing moved on the", "estuary", "until the tide"),
                ),
                busy = false, canMore = true, onQuery = {}, onMore = {}, onGo = {},
                chapterTitles = mapOf("ch2.xhtml" to "The Valley"), showChapterFilter = true,
            )
        }
    }

    @Test fun annotations() = shoot("annotations", 822, 1250) {
        val marks = listOf(
            Mark("m1", "highlight", 0xFFFFD54F.toInt(), "The peregrine does not hunt; it waits for the world to move first.", "", "loc", 1_700_000_000_000),
            Mark("m2", "note", 0xFF7EE0C3.toInt(), "Nothing in the valley moved for an hour.", "Baker's patience is the whole book.", "loc", 1_700_000_100_000),
            Mark("m3", "highlight", 0xFFFFD54F.toInt(), "He wrote in the margins, as if the margins were the field.", "", "loc", 1_700_000_200_000),
        )
        Column(Modifier.fillMaxSize().padding(horizontal = Dim.screenPad.dp)) {
            AnnotationsContent("The Peregrine", marks, {}, {}, {}, {})
        }
    }

    @Test fun library_list() = shoot("library-list", 822, 1200) {
        val st = store(true)
        runBlocking { st.saveSettings { it.copy(grid = false) } }
        LibraryScreen(st, null, {}, {}, {}, {}, {})
    }

    // The last screens with no picture: the TTS sheet, backup, collections, the catalog's first page and the
    // update sheet. Each is a place a user lands on purpose, and none had been drawn once.
    // Cast on, so the four audition pads are in the picture: they are the answer to a sheet that used to ask a
    // reader to pick between four numbers.
    @Test fun tts_sheet() = shoot("sheet-tts", 822, 1660) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
            TtsSheet(ReaderPrefs(), sleepChoice = 15, onRate = {}, onSleep = {}, onStop = {},
                cast = BookCast(enabled = true), speakers = listOf("Alba", "Mateo"), onPreview = {})
        }
    }

    @Test fun backup() = shoot("backup", 822, 1400) {
        BackupScreen(BackupUi(), store(true), {}, {}, {}, null, {}, {})
    }

    @Test fun collections() = shoot("collections", 822, 1200) {
        val st = store(true)
        runBlocking {
            st.put(Book("c1", "The Peregrine", "J. A. Baker", "file:///p.epub", status = Status.READING,
                progress = 0.42f, collections = listOf("Favourites"), tags = listOf("nature")))
        }
        CollectionsScreen(st, {})
    }

    @Test fun catalog() = shoot("catalog", 822, 1400) {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        CatalogScreen(store(true), app.kairn.data.Library(ctx, store(true), app.kairn.data.ReadiumHelper(ctx)),
            app.kairn.data.OpdsClient("0.9.0"), {})
    }

    @Test fun update_sheet() = shoot("sheet-update", 822, 760) {
        val ui = UpdateUi().apply {
            open = true
            release = app.kairn.data.Update.Release(
                version = "0.9.1", url = "https://example.com/kairn.apk", size = 12_400_000,
                notes = "The shelf gives half its screen back. Book detail stops listing what it does not have.",
                page = "https://example.com/release",
            )
        }
        // Not UpdateSheet: a KSheet is a Dialog under Robolectric and its body never lays out, which is why
        // UpdateContent exists as its own composable.
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) { UpdateContent(ui, {}, {}, {}) }
    }

    @Test fun update_latest() = shoot("sheet-update-latest", 822, 620) {
        val ui = UpdateUi().apply { open = true; message = "Kairn 0.9.0 is the latest version." }
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) { UpdateContent(ui, {}, {}, {}) }
    }

    @Test fun library_empty() = shoot("library-empty", 822, 1200) {
        LibraryScreen(store(false), null, {}, {}, {}, {}, {})
    }

    @Test fun library_books() = shoot("library-books", 822, 1400) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // Two defects off the same phone screenshot of 1.1.1, both drawn: the three status chips wrapped to two rows
    // ("Finished 8" alone on the second), and a 28dp black band sat beside the collection chips - the row's fade,
    // painted in the background colour over a background that is a wash. One collection is the case where there
    // is nothing to scroll to, so the mark must be gone; five is the case where the fade must appear but the chips
    // must fade out of the wash rather than into a rectangle.
    @Test fun library_chips() = shoot("library-chips", 822, 1300) {
        LibraryScreen(storeCols(1), null, {}, {}, {}, {}, {})
    }

    @Test fun library_chips_many() = shoot("library-chips-many", 822, 1300) {
        LibraryScreen(storeCols(5), null, {}, {}, {}, {}, {})
    }


    // A 360dp phone with five collections: the third chip is cut by the screen edge, which is the case the fade
    // exists for. It must fade to the wash - a mask, not a band - and a chip that ends before the edge in the shot
    // above proves the other half: nothing to scroll to, nothing drawn.
    @Test fun library_chips_narrow() = shoot("library-chips-narrow", 720, 1300) {
        LibraryScreen(storeCols(5), null, {}, {}, {}, {}, {})
    }


    // The accent is one setting that repaints every control, so it has to be seen on a screen full of controls and
    // not only on the row of dots that sets it: same library, Ocean instead of Mint.
    // The one open loop, drawn: the last book named at its chapter, above the shelf of the rest.
    @Test fun library_resume() = shoot("library-resume", 822, 1400) {
        val st = Store.forTesting(Files.createTempDirectory("kairn-shots").toFile())
        runBlocking { st.load() }
        val now = System.currentTimeMillis()
        st.put(Book("b1", "The Peregrine", "J. A. Baker", "file:///peregrine.epub", status = Status.READING,
            progress = 0.42f, lastRead = now - 3_600_000L, words = 78_201,
            locator = """{"href":"ch12.xhtml","title":"Chapter 12"}"""))
        st.put(Book("b2", "Anna Karenina", "Leo Tolstoy", "file:///ak.epub", status = Status.FINISHED, progress = 1f, lastRead = now - 86_400_000L))
        st.put(Book("b3", "Solenoid", "Mircea C\u0103rt\u0103rescu", "file:///sol.epub", progress = 0.1f, lastRead = now - 2 * 86_400_000L))
        LibraryScreen(st, null, {}, {}, {}, {}, {})
    }

    @Test fun library_ocean() = shoot("library-ocean", 822, 1400, accent = Accent.OCEAN) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // The same library in a different wash: the ambient choice has to be visible behind the panels and in the
    // margins, not only in the row of 46dp dots that sets it.
    @Test fun library_sunset() = shoot("library-sunset", 822, 1400, ambient = Ambient.SUNSET) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // All five, drawn side by side: the point of an accent setting is that the app still looks like itself in each,
    // and that is a thing to see rather than to assert.
    // Three drawn pages above the type sliders, and three drawn bars in Settings: a preset has to look like the
    // page or the bar it gives you, and that is only reviewable as a picture.
    @Test fun reading_defaults() = shoot("reading-defaults", 822, 1500) {
        Column(Modifier.fillMaxSize().background(K.bg).padding(16.dp)) {
            ReadingDefaults(ReaderPrefs()) {}
        }
    }

    /**
     * Accent.MATCH, with the colour the first book's own cover actually yields - so the shot proves the setting
     * reaches the theme and not just the enum. The sampling itself is a unit test (PresetsTest), because a colour
     * read out of a bitmap is arithmetic and a rendered chip is not.
     */
    // The two new rows at 2.0x: "Comfortable" and "Large print" are the longest labels any preset row carries, and
    // a three-across row on a phone is exactly where they would clip.
    @Test fun reading_defaults_huge() = shoot("reading-defaults-huge", 822, 2200, fontScale = 2.0f) {
        Column(Modifier.fillMaxSize().background(K.bg).padding(16.dp)) {
            ReadingDefaults(ReaderPrefs()) {}
        }
    }

    @Test fun library_cover() {
        val st = store(true)
        val book = st.books.value.first()
        shoot("library-cover", 822, 1400, accent = Accent.MATCH, coverAccent = CoverAccent.of(RuntimeEnvironment.getApplication(), st, book)) {
            LibraryScreen(store(true), null, {}, {}, {}, {}, {})
        }
    }

    @Test fun library_accents() {
        Accent.entries.forEach { a ->
            shoot("accent-${a.name.lowercase()}", 822, 1400, accent = a) {
                LibraryScreen(store(true), null, {}, {}, {}, {}, {})
            }
        }
    }

    // Breadth: every shot until now was 411 dp wide. A tablet is 600 dp and three screens lay out differently
    // there - the shelf's grid picks its own columns, settings has room it has never used, and the reader
    // switches to a spread. None of that had been looked at once.
    @Config(qualifiers = "w600dp-h900dp-xhdpi")
    @Test fun library_wide() = shoot("library-wide", 1200, 1600) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    @Config(qualifiers = "w600dp-h900dp-xhdpi")
    @Test fun settings_wide() = shoot("settings-wide", 1200, 5800) {
        SettingsScreen(store(false), {}, {}, {})
    }

    // The app in Japanese, drawn full length so the language card is in the picture: six names, none of them
    // English, and the section labels around them are the translation itself. Long strings break layouts that
    // English never breaks, so this is a layout probe as much as a copy for the README.
    @Config(qualifiers = "ja-rJP-w411dp-h891dp-xhdpi")
    @Test fun settings_ja() = shoot("settings-ja", 822, 5800) {
        SettingsScreen(store(false), {}, {}, {})
    }

    // The same app, the same books, the chrome in Japanese. The shelf is where a reader spends their time, so it is
    // the screen worth showing in another language.
    @Config(qualifiers = "ja-rJP-w411dp-h891dp-xhdpi")
    @Test fun library_ja() = shoot("library-ja", 822, 1782) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // The filter's own chosen state, which no shot had ever shown: the mint cell, the count inside it, and the
    // list underneath reduced to the one book it keeps.
    @Test fun library_filter() = shoot("library-filter", 822, 1782) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {}, initialStatus = Status.READING)
    }

    // A shelf selected: the status control gains a chip above it, and the collections row below keeps saying
    // which shelf is on.
    @Test fun library_shelf() = shoot("library-shelf", 822, 1782) {
        LibraryScreen(storeCols(5), "Shadow Slave", {}, {}, {}, {}, {})
    }

    // Japanese at 1.5x on a 360dp phone: the widest labels in the app in the tightest track. 読書中 is three
    // full-width glyphs where "Reading" is seven narrow ones, so this is where a cell runs out of room first.
    @Config(qualifiers = "ja-rJP-w360dp-h720dp-xhdpi")
    @Test fun library_ja_big() = shoot("library-ja-big", 720, 1440, fontScale = 1.5f) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    @Config(qualifiers = "w600dp-h900dp-xhdpi")
    @Test fun reader_wide() = shoot("reader-wide", 1200, 1600) {
        ReaderScreen(ui(), readerUi(ThemeId.LIGHT), isTablet = true, toast = ToastState(), act = NoReader, wpm = 240)
    }

    // Rotated. Every shot in this file is portrait, and rotation is not a resize: the width the library is
    // handed decides whether the filter fits with its counts, the reader decides whether it has a spread, and a
    // sheet that is 3400dp tall when standing has to become something else when it is only 411dp tall.
    @Config(qualifiers = "w891dp-h411dp-xhdpi")
    @Test fun library_land() = shoot("library-land", 1782, 822) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    @Config(qualifiers = "w891dp-h411dp-xhdpi")
    @Test fun reader_land() = shoot("reader-land", 1782, 822) {
        ReaderScreen(ui(), readerUi(ThemeId.LIGHT), isTablet = true, toast = ToastState(), act = NoReader, wpm = 240)
    }

    @Config(qualifiers = "w891dp-h411dp-xhdpi")
    @Test fun display_sheet_land() = shoot("sheet-display-land", 1782, 1000) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp).padding(top = 8.dp)) {
            DisplaySheet(ReaderPrefs(), {}, onReset = {}, onApplyToAll = {}, maxHeight = 1000.dp)
        }
    }

    @Test fun library_narrow() = shoot("library-narrow", 720, 1200) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // 360dp at 1.5x type, which is the case where a row measured against the words "Back up now" runs out of
    // room: the nudge is the one control that measures its own label before laying out.
    @Test fun library_narrow_big() = shoot("library-narrow-big", 720, 1400, fontScale = 1.5f) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // The first screen a new install shows, and the screen every book arrives through. Neither had ever
    // been drawn: the library was reviewed six times before anyone looked at the way into it.
    @Test fun onboarding() = shoot("onboarding", 822, 1400) {
        OnboardingScreen(store(false), {})
    }

    // Onboarding at 2x: this page draws the same five-tone row the Display sheet does, and it is the one screen
    // a new install sees before any setting exists to fix.
    @Test fun onboarding_huge() = shoot("onboarding-huge", 822, 2400, fontScale = 2.0f) {
        OnboardingScreen(store(false), {})
    }

    @Test fun add_books() = shoot("add-books", 822, 1500) {
        AddBooksScreen(store(true), {}, {}, {}, { _, _ -> })
    }

    @Test fun settings() = shoot("settings", 822, 6800) {
        SettingsScreen(store(false), {}, {}, {})
    }

    /**
     * Every wash at the strength the backdrop actually paints, side by side. "Is it clear enough" is a question
     * about a 411dp phone in a dim room, so it is answered with a picture at that size — the 46dp swatch shows the
     * recipe, not the effect.
     */
    @Test fun ambient_washes() = shoot("ambient-washes", 822, 1200) {
        Column(Modifier.fillMaxSize()) {
            // Two rows of five: ten named washes, and a lone pair on a third row would read as an afterthought.
            Ambient.entries.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    row.forEach { a ->
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            // Custom and Match are given hues of their own here: at the default 168 both would be
                            // teal, and a reference sheet that shows three identical teals proves nothing.
                            val hue = when (a) {
                                Ambient.CUSTOM -> 197
                                Ambient.MATCH -> 38
                                else -> 168
                            }
                            CompositionLocalProvider(
                                LocalAmbient provides a,
                                LocalWash provides washFor(a, hue, coverHue = if (a == Ambient.MATCH) 38 else null),
                            ) {
                                Box(Modifier.fillMaxSize().ambientWash())
                            }
                            Text(
                                a.name.lowercase().replaceFirstChar(Char::uppercase), color = K.txt,
                                fontSize = 22.sp, modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Custom: the hue rail and the wash it paints, together. A rail alone is a picture of a colour wheel; the tile
     * above it is the only proof that 197 degrees lands somewhere worth looking at.
     */
    @Test fun settings_custom() = shoot("settings-custom", 822, 7000, ambient = Ambient.CUSTOM, washHue = 197) {
        val st = store(false)
        st.saveSettings { it.copy(ambient = Ambient.CUSTOM, washHue = 197) }
        SettingsScreen(st, {}, {}, {})
    }

    /**
     * Match: the wash takes its hue from the cover the shelf is between readings of - the same read the app does,
     * through CoverAccent, so this is the colour a reader with the setting on would actually get.
     */
    @Test fun library_match() {
        val st = store(true)
        val book = st.books.value.first()
        shoot(
            "library-match", 822, 1400, ambient = Ambient.MATCH,
            coverAccent = CoverAccent.of(RuntimeEnvironment.getApplication(), st, book),
        ) { LibraryScreen(st, null, {}, {}, {}, {}, {}) }
    }

    // The third answer to "switch automatically": a window the reader picks, which the app decides instead of
    // asking the phone where it thinks the sun is.
    // Large type, three tiles: the longest label in the app set is スケジュール in the same width.
    @Test fun settings_schedule_big() = shoot("settings-schedule-big", 822, 8700, fontScale = 1.3f) {
        val st = store(false)
        st.saveSettings { it.copy(autoSwitch = true, autoMode = "SCHEDULE", theme = ThemeId.LIGHT) }
        SettingsScreen(st, {}, {}, {})
    }

    @Test fun settings_schedule() = shoot("settings-schedule", 822, 6700) {
        val st = store(false)
        st.saveSettings { it.copy(autoSwitch = true, autoMode = "SCHEDULE") }
        SettingsScreen(st, {}, {}, {})
    }

    @Test fun reader_dark() = shoot("reader-dark") {
        ReaderScreen(ui(), readerUi(ThemeId.DARK), isTablet = false, toast = ToastState(), act = NoReader, wpm = 240)
    }

    // The three sheet bodies nobody had ever drawn. Every sheet is a Dialog under Robolectric, so the wrapper
    // never lays out - the body is the thing to shoot, and the body is where a wrong label lives.
    // A sheet body carries no padding of its own: KSheet's Column supplies Dim.screenPad, so a body shot raw
    // draws flush left and clips at the right edge, which reads as a layout bug that is not in the app.
    @Test fun display_sheet() = shoot("sheet-display", 822, 3400) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp).padding(top = 8.dp)) {
            // With both footers drawn: reset this book, and the one that hands this page to every other book.
            DisplaySheet(ReaderPrefs(), {}, onReset = {}, onApplyToAll = {}, maxHeight = 3400.dp)
        }
    }

    @Test fun display_sheet_huge() = shoot("sheet-display-huge", 822, 6200, fontScale = 2.0f) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp).padding(top = 8.dp)) {
            DisplaySheet(ReaderPrefs(), {}, onReset = {}, onApplyToAll = {}, maxHeight = 6200.dp)
        }
    }

    @Test fun stats_sheet() = shoot("sheet-stats", 822, 1180) {
        val today = java.time.LocalDate.now()
        val days = (0 until 14).associate { back ->
            today.minusDays(back.toLong()).toString() to (if (back % 4 == 0) 0 else 12 + (back * 7) % 55)
        } + (today.toString() to 24)   // a goal is only worth drawing on a day that has something in it
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
            StatsContent(ReadingStats(days = days, finished = setOf("b2")), finishedBooks = 7, goal = 30)
        }
    }

    // The same sheet on a day the goal is behind you: the bar is full and the line says so.
    // The sheet a phone below Android 12 gets: no RenderEffect, so no frost, and the opaque glass it has always had.
    // Haze cannot be captured in this harness at all - it draws through a RenderNode and this paints into a software
    // Bitmap - so the real frost is a thing only hardware shows. This is the state every other device stays in.
    @Test fun sheet_frost_fallback() = shoot("sheet-frost-fallback", 822, 1180) {
        val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        Box(Modifier.fillMaxSize()) {
            LibraryScreen(store(true), null, {}, {}, {}, {}, {})
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(430.dp)
                    .clip(shape).glassSurface(shape, fill = Glass.sheetSolid)
                    .padding(horizontal = Dim.screenPad.dp, vertical = 18.dp),
            ) {
                Column {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).background(Color(0x52FFFFFF), RoundedCornerShape(4.dp)))
                    Text("Solenoid", style = KType.h2, modifier = Modifier.padding(top = 14.dp))
                    Text("Mircea Cărtărescu", style = KType.body, color = K.dim)
                    Spacer(Modifier.height(16.dp))
                    Text("Continue reading", style = KType.body, color = K.txt, modifier = Modifier.padding(vertical = 12.dp))
                    Text("Add to collection", style = KType.body, color = K.txt, modifier = Modifier.padding(vertical = 12.dp))
                    Text("Remove from library", style = KType.body, color = K.dim, modifier = Modifier.padding(vertical = 12.dp))
                }
            }
        }
    }

    @Test fun stats_sheet_goal_met() = shoot("sheet-stats-met", 822, 1180) {
        val today = java.time.LocalDate.now()
        val days = (1 until 14).associate { back ->
            today.minusDays(back.toLong()).toString() to (if (back % 4 == 0) 0 else 12 + (back * 7) % 55)
        } + (today.toString() to 47)
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
            StatsContent(ReadingStats(days = days, finished = setOf("b2")), finishedBooks = 7, goal = 30)
        }
    }

    @Test fun stats_sheet_empty() = shoot("sheet-stats-empty", 822, 1100) {
        Column(Modifier.padding(horizontal = Dim.screenPad.dp)) { StatsContent(ReadingStats(), finishedBooks = 0) }
    }

    // The sheet that corrects an import: a catalog's OPF is often wrong about the series, and the shelf sorts
    // by it, so a bad one is visible for ever.
    @Test fun edit_book() = shoot("sheet-edit", 822, 1500) {
        val b = Book("b1", "The Peregrine", "J. A. Baker", "file:///peregrine.epub", series = "Nature Writing", seriesIndex = 2.0)
        Column(Modifier.fillMaxSize().padding(horizontal = Dim.screenPad.dp)) {
            EditBookContent(b, store(false)) {}
        }
    }

    @Test fun library_big() = shoot("library-big", 822, 1700, fontScale = 1.3f) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    @Test fun settings_big() = shoot("settings-big", 822, 8700, fontScale = 1.3f) {
        SettingsScreen(store(false), {}, {}, {})
    }

    // 2.0 is the top of Android's type scale, not a hypothetical: a phone set that high renders every row in
    // this app for the first time here.
    @Test fun settings_huge() = shoot("settings-huge", 822, 12100, fontScale = 2f) {
        SettingsScreen(store(false), {}, {}, {})
    }

    @Test fun library_huge() = shoot("library-huge", 822, 2600, fontScale = 2f) {
        LibraryScreen(store(true), null, {}, {}, {}, {}, {})
    }

    // A finished book: its primary button is Read again, not a Continue that lands on the last page.
    @Test fun book_detail_finished() = shoot("book-detail-finished", 822, 1500) {
      Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
        BookDetailContent(
            book = Book(
                "b1", "The Peregrine", "J. A. Baker", "file:///peregrine.epub",
                status = Status.FINISHED, progress = 1f,
            ),
            store = store(false), size = 1_734_221L, expanded = true, wpm = 240,
            onExpand = {}, onExport = {}, onToggleFinished = {}, onOpen = {}, onReadAgain = {}, onEdit = {}, onRemove = {},
        )
      }
    }

    @Test fun book_detail() = shoot("sheet-book", 822, 1500) {
      Column(Modifier.padding(horizontal = Dim.screenPad.dp)) {
        BookDetailContent(
            book = Book(
                "b1", "The Peregrine", "J. A. Baker", "file:///peregrine.epub",
                status = Status.READING, progress = 0.42f,
            ),
            store = store(false), size = 1_734_221L, expanded = true, wpm = 240,
            onExpand = {}, onExport = {}, onToggleFinished = {}, onOpen = {}, onEdit = {}, onRemove = {},
        )
      }
    }

    @Test fun reader_light() = shoot("reader-light") {
        ReaderScreen(ui(), readerUi(ThemeId.LIGHT), isTablet = false, toast = ToastState(), act = NoReader, wpm = 240)
    }

    /** Chrome only: with no publication the page area is blank and the bars are what there is to judge. */
    private fun ui() = ReaderUiState().apply {
        loading = false
        bars = true
        bookTitle = "The Peregrine"
        chapterTitle = "Chapter Three"
        prefs = ReaderPrefs()
    }
}

/** The reader's callbacks, all still: a shot does not turn pages. */
private object NoReader : ReaderActions {
    override fun close() {}
    override fun toggleBars() {}
    override fun touched() {}
    override fun goTo(locator: Locator) {}
    override fun preload(locator: Locator) {}
    override fun setPrefs(p: ReaderPrefs) {}
    override fun applyPrefsToAll() {}
    override fun previewVoice(slot: Int) {}
    override fun resetPrefs() {}
    override fun toggleBookmark(bookmarked: Boolean) {}
    override fun saveNote(target: NoteTarget, text: String) {}
    override fun updateNote(id: String, text: String) {}
    override fun deleteMark(m: Mark) {}
    override fun deleteBook() {}
    override fun exportNotes() {}
    override fun search(query: String) {}
    override fun toggleTts() {}
    override fun stopTts() {}
    override fun setCastEnabled(on: Boolean) {}
    override fun setCastVoice(speaker: String, slot: Int) {}
    override fun setSpeechRate(rate: Float) {}
    override fun setSleepTimer(minutes: Int) {}
    override fun toggleAutoScroll() {}
    override fun searchMore() {}
}

/** Where the PNGs land: Hermes's scratch dir, so `vision_analyze` can read them straight back. */
internal object Shot {
    val dir: File = File(System.getenv("KAIRN_SHOT_DIR") ?: "C:/Users/Noah/AppData/Local/hermes/cache/scratch")
        .also { it.mkdirs() }
}
