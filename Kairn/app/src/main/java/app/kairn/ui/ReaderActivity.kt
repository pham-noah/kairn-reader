@file:OptIn(
    org.readium.r2.shared.ExperimentalReadiumApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package app.kairn.ui


import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import android.os.Build
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.core.text.HtmlCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.kairn.KairnApp
import app.kairn.R
import app.kairn.data.*
import app.kairn.ui.kit.ToastState
import app.kairn.ui.theme.A
import app.kairn.ui.theme.readerUi
import app.kairn.ui.theme.KairnTheme
import app.kairn.ui.theme.accentPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.content.content
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.search.SearchIterator
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.AbsoluteUrl
import java.util.UUID
import androidx.compose.runtime.remember

/** The navigator, the input events and the debounced save; everything drawn is ReaderScreen. */
class ReaderActivity : AppCompatActivity(), ReaderActions {
    companion object {
        const val EXTRA_ID = "book_id"
        const val EXTRA_LOCATOR = "locator"          // a search hit opens the book at that place
        const val EXTRA_RESTART = "restart"          // "Read again": open at page one, ignore the saved place
        private const val PAGE_SIZE = 100
    }

    private val app get() = application as KairnApp
    private lateinit var bookId: String
    /** A search hit's locator: where to open instead of the saved position. */
    private var startLocator: String? = null
    /** Read again: the saved locator is ignored for this open (null locator = the first position). */
    private var restart = false
    /** The finish toast has been shown this open; a second arrival at the end says nothing. */
    private var finishNoted = false
    private var pub: Publication? = null
    private var nav: EpubNavigatorFragment? = null
    private lateinit var container: FragmentContainerView

    /** All screen state; Compose observes these fields, the Activity only mutates them. */
    private val ui = ReaderUiState()
    private val toast = ToastState()

    private var prefsTouched = false     // did this session change this book's own settings
    private var rtl = false
    private var canScrollChapter = false
    private var loggedScroll = false
    private var positionsPerHref: Map<String, Int> = emptyMap()   // how many positions each chapter holds
    private var positionsByHref: Map<String, List<Locator>> = emptyMap()
    private val parsedMarkLocators = HashMap<String, Locator>()    // mark id -> locator, parsed once per session
    private val measuredChapters = HashSet<String>()              // each chapter feeds the pace once
    private var searchJob: Job? = null
    private val wordSplit = Regex("\\s+")
    // Every write to this book's record goes through one place; see ReaderWriter.
    private val writer by lazy { ReaderWriter(app.store, bookId) }
    private val session by lazy { ReaderSession(this, app.readium, lifecycleScope, app.positionsCache) }

    // Read aloud with the screen off is a media notification, and since Android 13 the shade drops it without
    // this permission - the service still runs, so the silence is the confusing part. Asked once, at the first
    // sentence, because that is the moment it is worth something.
    private val notifyLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private var askedToNotify = false

    private fun askToNotify() {
        if (askedToNotify || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        askedToNotify = true
        notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    private val exportNotesLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { u ->
        val b = app.store.get(bookId)
        // This callback runs on the main thread: annotationsMarkdown() and the write are disk IO, so both run on IO.
        if (u != null && b != null) lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                contentResolver.openOutputStream(u)?.use { it.write(b.annotationsMarkdown().toByteArray()) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // No restored fragment (there is no factory); the reader reopens from the saved position. R-09
        super.onCreate(null)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        bookId = intent.getStringExtra(EXTRA_ID) ?: return finish()
    startLocator = intent.getStringExtra(EXTRA_LOCATOR)
        restart = intent.getBooleanExtra(EXTRA_RESTART, false)
        // Held as state: the manifest handles uiMode itself, so a day/night switch must land here.
        ui.night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        container = FragmentContainerView(this).apply { id = View.generateViewId() }
        val root = FrameLayout(this)
        root.addView(container, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(ComposeView(this).apply {
            setContent {
                // collectAsState, not .value: a StateFlow read in composition is not observed.
                val s by app.store.settings.collectAsState()
                // A schedule has to land while the book is open - 21:00 arrives without a configuration change, so
                // a minute's tick is what makes "dark from 21:00" true rather than "dark next time you open it".
                LaunchedEffect(s.autoSwitch, s.autoMode, s.nightFrom, s.nightTo) {
                    if (!usesSchedule(s)) return@LaunchedEffect
                    while (true) {
                        ui.clockNight = isNightNow(from = s.nightFrom, to = s.nightTo)
                        kotlinx.coroutines.delay(60_000)
                    }
                }
                LaunchedEffect(ui.clockNight) { if (usesSchedule(s)) applyPrefs() }
                // Hiding a mode while it runs would leave it running with no control on screen, so switching
                // read aloud or auto scroll off in Settings stops them here.
                LaunchedEffect(s.barHidden) {
                    if (BarItem.READ_ALOUD in s.barHidden && ui.speech.on) stopTts()
                    if (BarItem.AUTO_SCROLL in s.barHidden) autoScroll.stop()
                }
                // Accent.MATCH: the book's own cover, so the chrome and the page belong to the same object. Read
                // through the reader's own book id rather than the last-opened one - the shelf may have moved on
                // while this activity is still on screen.
                val coverAccent = if (s.accent == Accent.MATCH || s.ambient == Ambient.MATCH) {
                    remember(bookId) {
                        app.store.get(bookId)?.let { CoverAccent.of(this@ReaderActivity, app.store, it) }
                    }
                } else null
                KairnTheme(
                    glass = s.glass, ambient = s.ambient, haptics = s.haptics, accent = s.accent,
                    coverAccent = coverAccent, washStrength = s.washStrength, washHue = s.washHue,
                ) {
                    ReaderScreen(
                        ui = ui,
                        colors = readerUi(prefsApplier.theme(ui.prefs), ui.prefs.pageColor, ui.prefs.inkColor),
                        isTablet = isTablet, toast = toast, act = this@ReaderActivity, wpm = s.readingWpm,
                        hidden = s.barHidden,
                        order = s.barOrder,
                        autoHide = s.hideBars,
                    )
                }
            }
        }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        val book = app.store.get(bookId)
        if (book != null) {
            applyBook(book)
            lifecycleScope.launch {
                // The book's own cast, read off the main thread: every speak and the sheet read this state,
                // never the disk. It lands long before a finger can reach Read aloud.
                ui.speech.cast = withContext(Dispatchers.IO) { app.store.loadCast(bookId) }
                openBook(book)
            }
        } else lifecycleScope.launch {
            // A cold "Open with" can arrive before the first library read finishes: wait, then retry.
            app.store.awaitLoaded()
            val late = app.store.get(bookId) ?: return@launch finish()
            applyBook(late)
            ui.speech.cast = withContext(Dispatchers.IO) { app.store.loadCast(bookId) }
            openBook(late)
        }
        // Bind text-to-speech while the book is already open: the engine's cold bind is seconds long, and
        // paying for it inside the tap is what made "Read aloud" read as a dead button. Started after the
        // first layout pass so the bind overlaps the page load rather than competing with it - a delay
        // measured from onCreate left the whole of a quick "open, tap Read aloud" inside the bind.
        window.decorView.post { speech.warm() }
    }

    /** The parts of the reader that come straight from the stored record. */
    private fun applyBook(book: Book) {
        ui.bookTitle = book.title
        ui.bookWords = book.words                      // cached: no counting at all on a second open
        ui.prefs = book.prefs ?: app.store.settings.value.defaults
        ui.marks = book.marks
        if (app.store.settings.value.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private suspend fun openBook(book: Book) {
        val t0 = SystemClock.elapsedRealtime()
        // Palette order in Tokens.kt decides these labels, and the system selection menu shows them.
        val colourLabels = session.colourLabels()
        val highlightCallback = HighlightActionModeCallback(
            colourLabels,
            copyLabel = getString(R.string.s_menu_copy),
            noteLabel = getString(R.string.s_menu_note),
            shareLabel = getString(R.string.s_menu_share),
            lookupLabel = getString(R.string.s_menu_look_up),
            onCopy = { copySelection() },
            // All named: a trailing lambda now binds to onLookup, which is the last parameter.
            onHighlight = { c, done -> highlightSelection(c) { done() } },
            onNote = { done -> startNote(done) },
            onShare = { done -> shareSelection(done) },
            onLookup = { done -> lookUpSelection(done) },
            showShare = { app.store.settings.value.shareSelection },
            showLookup = { app.store.settings.value.lookupSelection },
        )
        val prepared = session.prepare(book, highlightCallback) { publication, computed, ms, fromCache ->
            ui.positions = computed
            positionsPerHref = computed.groupingBy { it.href.toString() }.eachCount()   // the whole-book time estimate needs this share
            positionsByHref = computed.groupBy { it.href.toString() }                    // read-aloud follow, per 300 ms tick
            measurePending()                                                            // a chapter measured before this arrived
            Log.i("KairnPerf", "positions n=${computed.size} ${if (fromCache) "cached" else "${ms}ms"}")
            // Import already counted the words. A record imported before that existed is counted once here.
            if (ui.bookWords == 0) {
                val t0w = SystemClock.elapsedRealtime()
                val words = withContext(Dispatchers.IO) { app.readium.countWords(publication) }
                if (words > 0) {
                    ui.bookWords = words
                    writer.saveWords(words)
                }
                Log.i("KairnPerf", "words=$words ${SystemClock.elapsedRealtime() - t0w}ms (counted on open)")
            }
        }
        if (prepared == null) {                             // N-04: message, never a crash
            writer.markBroken(); ui.error = "bad"; ui.loading = false; return
        }
        pub = prepared.publication
        ui.pub = prepared.publication   // state: Contents and the seek fallback read it during composition
        rtl = prepared.rtl
        ui.chapterTitles = prepared.chapterTitles
        val factory = prepared.factory

        supportFragmentManager.fragmentFactory = factory.createFragmentFactory(
            initialLocator = (startLocator ?: book.locator.takeUnless { restart })?.let { runCatching { Locator.fromJSON(JSONObject(it)) }.getOrNull() },
            initialPreferences = prefsApplier.epub(ui.prefs),
            listener = object : EpubNavigatorFragment.Listener {
                override fun shouldFollowInternalLink(link: Link, context: HyperlinkNavigator.LinkContext?): Boolean {
                    if (context is HyperlinkNavigator.FootnoteContext) {   // R-08: footnote pop-up
                        ui.footnote = HtmlCompat.fromHtml(context.noteContent, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
                        return false
                    }
                    ui.jumpBack = nav?.currentLocator?.value                  // R-08: remember where we were
                    return true
                }

                override fun onExternalLinkActivated(url: AbsoluteUrl) {}   // external links are ignored
            },
            // A-02: the system selection menu (long-press) gets Kairn's highlight colours.
            configuration = prepared.configuration,
        )
        supportFragmentManager.commitNow { replace(container.id, EpubNavigatorFragment::class.java, Bundle(), "reader") }
        val n = supportFragmentManager.findFragmentByTag("reader") as EpubNavigatorFragment
        nav = n
        // Keep the loading cover until the first locator arrives: the navigator opens at the saved
        // position, and clearing it now would flash the top of the chapter before it settles.

        n.addInputListener(object : InputListener {            // R-07: tap zones
            override fun onTap(event: TapEvent): Boolean {
                ui.touches++                    // a tap is attention: the auto-hide count starts again
                // R-07: a third of the width each side pages, the middle turns the bars. Scroll mode has no
                // pages, so while the chapter actually scrolls the edges are inert - but a chapter too short
                // to scroll keeps them, or the page is a dead end. The rule is ReaderLogic.tapAction.
                val w = container.width.toFloat()
                when (ReaderLogic.tapAction(event.point.x, w, rtl, ui.prefs.scroll, canScrollChapter)) {
                    ReaderLogic.TapAction.BACK -> n.goBackward(true)
                    ReaderLogic.TapAction.FORWARD -> n.goForward(true)
                    ReaderLogic.TapAction.CHROME -> toggleBars()
                }
                return true
            }
        })

        // Readium's R2BasicWebView overrides onScrollChanged, so setOnScrollChangeListener never
        startScrollWatcher(n)

        // Timing: how long the whole open took (parse + navigator + first position).
        android.util.Log.i("KairnPerf", "openBook ${SystemClock.elapsedRealtime() - t0}ms title='${book.title.take(32)}'")

        // R-09: save the position, debounced. The UI state follows every locator immediately; only
        val progress = ReaderProgress()
        lifecycleScope.launch {
            n.currentLocator.collectLatest { loc ->
                if (ui.loading) ui.loading = false        // first real position: reveal the page
                // WHOLE-BOOK progression, not the chapter's: the slider and the time left are about
                // the book (progression is the position inside the current resource, not the book).
                loc.locations.totalProgression?.let { ui.bookProgress = it.toFloat() }
                loc.locations.progression?.let { ui.chapterProgress = it.toFloat() }
                val title = loc.title ?: ""
                if (title != ui.chapterTitle) {
                    ui.chapterTitle = title          // a page turn inside one chapter must not touch it
                    speech.publishState()            // the notification names the chapter, so it moves with it
                }
                if (loc.href.toString() != ui.chapterHref) {
                    ui.chapterHref = loc.href.toString()
                    loadChapterWords(loc)
                    speech.preload(loc)                 // extract the chapter now, not inside the first tap
                    if (ui.speech.on && !ui.speech.starting) speech.speakFrom(loc)   // follow the reader into the next chapter
                }
                if (ui.jumpBack?.href == loc.href && ui.jumpBack?.locations?.progression == loc.locations.progression) ui.jumpBack = null
                delay(progress.delayFor())
                progress.markSaved()                  // on the write, not on the schedule
                savePosition(loc)
            }
        }
        // A-01: draw highlights when the marks change, not on every emission of the library flow,
        // which also fires for each position save and would rebuild all decorations every time.
        lifecycleScope.launch {
            app.store.books.map { list -> list.firstOrNull { it.id == bookId }?.marks }.distinctUntilChanged().collect { m ->
                m ?: return@collect
                ui.marks = m
                n.applyDecorations(m.filter { it.kind != "bookmark" }.mapNotNull { mk ->
                    // Parsed once per mark: every add or delete re-parsed all of them on the main thread.
                    val loc = parsedMarkLocators[mk.id]
                        ?: runCatching { Locator.fromJSON(JSONObject(mk.locator)) }.getOrNull()
                            ?.also { parsedMarkLocators[mk.id] = it }
                        ?: return@mapNotNull null
                    Decoration(mk.id, loc, Decoration.Style.Highlight(tint = mk.color))
                }, "marks")
            }
        }
        applyPrefs()
        applyWindow()
    }

    /** Cheap on the caller's thread: the writer hands the record to the store, which queues the disk write. */
    private fun savePosition(loc: Locator) {
        if (writer.savePosition(loc)) {
            writer.recordFinished()
            if (!finishNoted) {
                finishNoted = true
                val next = nextInSeries()
                if (next != null) {
                    toast.show(getString(R.string.toast_finished_next), getString(R.string.s_next_in_series)) { openNext(next) }
                } else {
                    // No next volume in the library: the win still lands, and the way back is the library -
                    // the shelf, where the Resume card is already pointing at the next unfinished book.
                    toast.show(getString(R.string.toast_finished))
                }
            }
        }
    }

    /** The next volume of this book's series, already in the library: same series, the smallest higher index. */
    private fun nextInSeries(): Book? {
        val me = writer.book() ?: return null
        val series = me.series?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val mine = me.seriesIndex ?: return null
        return app.store.books.value
            .filter { it.id != me.id && it.series.equals(series, ignoreCase = true) && !it.missing && !it.broken }
            .mapNotNull { b -> (b.seriesIndex ?: return@mapNotNull null).takeIf { it > mine }?.let { it to b } }
            .minByOrNull { it.first }?.second
    }

    /** Open the next volume where this one left off: its saved place, or its first page if never opened. */
    private fun openNext(next: Book) {
        app.store.get(next.id)?.let { b ->
            OpenPrefetch.warm(lifecycleScope, b.uri) { runCatching { app.readium.open(b.uri.toUri()) }.getOrNull() }
        }
        startActivity(
            Intent(this, ReaderActivity::class.java)
                .putExtra(EXTRA_ID, next.id)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** configChanges covers uiMode/orientation, so the Activity is not recreated: re-apply here. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ui.night = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        applyPrefs()
    }

    override fun onResume() {
        super.onResume()
        sessionStart = SystemClock.elapsedRealtime()      // DS-02: a reading session starts when the book shows
        SpeechService.onStop = { runOnUiThread { stopTts() } }
        // The other three roads into the reader that need no screen: the notification, the lock screen, and a
        // headset or car button, which all arrive through the same media session.
        SpeechService.onToggle = { runOnUiThread { toggleTts() } }
        SpeechService.onChapter = { step -> runOnUiThread { chapterStep(step) } }
        speech.publishState()
    }

    override fun onPause() {
        super.onPause()
        // Everything except the voice stops here; the foreground service is onStop's business, below.
        if (!ui.speech.on) { ui.speech.on = false; ui.speech.starting = false; ui.speech.paused = false }
        speech.clearFollow()
        autoScroll.stop()
        // The prefs write is debounced: a close inside that window would drop the last change. A book whose
        // prefs were never touched keeps a null record, so it goes on following the global defaults.
        if (prefsTouched) writer.savePrefs(ui.prefs)
        nav?.currentLocator?.value?.let(::savePosition)
        commitSession()
    }
    /**
     * The foreground service belongs to reading that is out of sight, and this - not [onPause] - is the moment
     * the page actually leaves the screen: home, the lock screen, another app.
     *
     * It cannot be onPause. onPause also runs when a dialog of our own opens over the reader - the notification
     * permission ask on the first play is the one that always does - and the reader is still looking at the book
     * then. Starting the service there would put an unearned "reading aloud" notification in the shade and start
     * the service for a page that never left. The device test for this handoff caught exactly that.
     *
     * A chapter still speaking keeps the service: the lock screen is the only way back into it from here, and a
     * notification that vanishes on pause cannot offer a Resume.
     */
    override fun onStop() {
        super.onStop()
        if (ui.speech.on) SpeechService.start(this) else SpeechService.stop(this)
    }

    override fun onDestroy() {
        closeSearch(); speech.shutdown(); pub?.close()
        SpeechService.onStop = null
        SpeechService.onToggle = null
        SpeechService.onChapter = null
        SpeechService.stop(this)
        super.onDestroy()
    }

    /**
     * DS-02: adds the time this session lasted to today's minutes. A glance at a page is not a session, so
     * anything under a minute is dropped - the file is a reading record, not a launch counter.
     */
    private fun commitSession() {
        val started = sessionStart
        sessionStart = 0L
        if (started == 0L) return
        val minutes = ((SystemClock.elapsedRealtime() - started) / 60_000L).toInt()
        if (minutes < 1) return
        app.store.saveStats { it.add(java.time.LocalDate.now().toString(), minutes) }
    }

    // ---- sleep timer (R-15) ----
    private var sleepJob: Job? = null
    private var sessionStart = 0L                       // DS-02: when this reading session began

    /**
     * Stops reading aloud after [minutes], or at the end of the chapter when [minutes] is negative, and off
     * at 0. Reading in bed is the one use of read-aloud where the thing that matters is that it stops.
     */
    override fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        sleepJob = null
        ui.speech.sleepChoice = minutes
        when {
            minutes == 0 -> return
            minutes < 0 -> toast.show(getString(R.string.toast_sleep_chapter))
            else -> {
                toast.show(resources.getQuantityString(R.plurals.reading_stops_in, minutes, minutes))
                sleepJob = lifecycleScope.launch {
                    delay(minutes * 60_000L)
                    endSleep()
                }
            }
        }
    }

    /** The timer fired (or the chapter ended under an end-of-chapter timer): stop the voice, keep the page. */
    private fun endSleep() {
        sleepJob?.cancel()
        sleepJob = null
        val wasReading = ui.speech.on
        ui.speech.sleepChoice = 0
        if (wasReading) {
            speech.stopVoice()
            ui.speech.on = false; ui.speech.starting = false; ui.speech.paused = false
            speech.clearFollow()
        }
        toast.show(getString(R.string.toast_sleep_done))
    }

    // ---- preferences (R-03, R-04, R-05, R-06, R-10) ----

    /** Tablet = the OS threshold (600dp shortest side). Two-page columns are a wide-screen idea. */
    private val isTablet: Boolean get() = resources.configuration.smallestScreenWidthDp >= 600

    /**
     * R-03/R-05/R-06/R-10: the prefs policy lives in [ReaderPrefsApplier] - it owns the settle delay, the
     * engine submission and the book's own record. The mapping itself stays in ReaderPrefsMapping, where it
     * is tested without an Activity.
     */
    private val prefsApplier by lazy {
        ReaderPrefsApplier(
            window = window,
            navigator = { nav },
            autoSwitch = { app.store.settings.value.autoSwitch },
            // A schedule is the app's own clock deciding; with it off this is still the system's answer.
            night = { if (usesSchedule(app.store.settings.value)) ui.clockNight else ui.night },
            isTablet = { isTablet },
            persist = { writer.savePrefs(it) },
            onLeavingScrollMode = { autoScroll.stop() },
            scope = lifecycleScope,
        )
    }

    // ---- auto scroll ----
    // R-07: the loop, the hold and the JS interval live in ReaderAutoScroll; the Activity decides when.
    private val autoScroll by lazy {
        ReaderAutoScroll(
            navigator = { nav },
            scrollSpeed = { ui.prefs.scrollSpeed },
            density = { resources.displayMetrics.density },
            scrolling = { ui.autoScrolling = it },
            scope = lifecycleScope,
        )
    }

    override fun toggleAutoScroll() {
        if (autoScroll.isRunning) { autoScroll.stop(); return }
        if (!ui.prefs.scroll) return                 // the toggle is only shown in scroll mode
        autoScroll.start()
    }

    /**
     * The UI state follows the drag immediately; [ReaderPrefsApplier] settles the value before the engine and
     * the disk see it, and onPause flushes it, so a quick close cannot lose the last change.
     */
    private fun updatePrefs(p: ReaderPrefs) {
        prefsTouched = true            // only a change of the reader's own makes the record per-book
        ui.prefs = p
        prefsApplier.schedule(p)
    }

    private fun applyPrefs() = prefsApplier.apply(ui.prefs)

    // ---- window (R-11) ----

    override fun toggleBars() { ui.touches++; ui.bars = !ui.bars; applyWindow() }

    override fun touched() { ui.touches++ }
    private fun applyWindow() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (app.store.settings.value.fullscreen && !ui.bars) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else c.show(WindowInsetsCompat.Type.systemBars())
    }

    // R-07: volume-key page turns. Not while a sheet is open: the search field and the note editor are in
    // this window, and a page turn must not fire while the reader is typing.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val turn = ReaderLogic.volumeTurn(
            up = keyCode == KeyEvent.KEYCODE_VOLUME_UP,
            down = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN,
            enabled = app.store.settings.value.volumeKeys,
            sheetOpen = ui.sheet != ReaderSheet.NONE,
        )
        val navigator = nav
        if (turn != ReaderLogic.VolumeTurn.NONE && navigator != null) {
            if (turn == ReaderLogic.VolumeTurn.BACK) navigator.goBackward(true) else navigator.goForward(true)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        // Swallowed for the same gate that took the press, so a page turn never leaves a volume change behind it.
        if (ReaderLogic.volumeTurn(
                keyCode == KeyEvent.KEYCODE_VOLUME_UP, keyCode == KeyEvent.KEYCODE_VOLUME_DOWN,
                app.store.settings.value.volumeKeys, ui.sheet != ReaderSheet.NONE,
            ) != ReaderLogic.VolumeTurn.NONE
        ) true
        else super.onKeyUp(keyCode, event)

    // Scroll mode: the pager pages on a sideways wobble, so a long horizontal drag is handled here.
    private var downX = 0f; private var downY = 0f; private var armed = false; private var tracking = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Before the scroll-mode gate: holding the page must stop the drift in any mode it can run in.
        if (autoScroll.isRunning) when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> autoScroll.hold()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> autoScroll.release()
        }
        if (!ui.prefs.scroll || ui.sheet != ReaderSheet.NONE) return super.dispatchTouchEvent(ev)

        // The threshold comes from Settings > Reading > "Swipe distance".
        val flick = app.store.settings.value.swipeThreshold * resources.displayMetrics.density
        val swipeOn = app.store.settings.value.swipeChapters
        // Only a touch that STARTS on the book may page it: both bars and the toast pill are Compose
        // content in this same window, and taking a flick that began on one of them swallowed the UP
        // before Compose saw it — the chapter turned under a control that never got its gesture.
        val inReadingArea = ReaderLogic.flickPagesFrom(ev.y, ui.topChromeBottomPx, ui.chromeTopPx, ui.toastTopPx, ui.toastBottomPx)
        fun flicks(dx: Float, dy: Float) = kotlin.math.abs(dx) > flick && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 3f
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = ev.x; downY = ev.y; armed = false; tracking = inReadingArea }
            MotionEvent.ACTION_MOVE -> {
                if (tracking && !armed && flicks(ev.x - downX, ev.y - downY)) armed = true
            }
            MotionEvent.ACTION_UP -> {
                val dx = ev.x - downX; val dy = ev.y - downY
                val wasArmed = armed; armed = false; val wasTracking = tracking; tracking = false
                if (wasTracking && (wasArmed || flicks(dx, dy))) {
                    ui.touches++
                    if (swipeOn) {
                        // Left drag shows the next chapter; right drag the previous one.
                        if (dx < 0) nav?.goForward(true) else nav?.goBackward(true)
                    }
                    return true                                  // consumed: the pager never sees it
                }
            }
            MotionEvent.ACTION_CANCEL -> { armed = false; tracking = false }
        }
        // Past the decision point: keep swallowing, so a wobbling scroll never pages.
        return if (armed) true else super.dispatchTouchEvent(ev)
    }

    /** Copies the current selection (the menu's Copy item, since Readium lets us own the menu). */
    private fun copySelection() = lifecycleScope.launch {
        val n = nav ?: return@launch
        val text = runCatching { n.currentSelection() }.getOrNull()?.locator?.text?.highlight ?: return@launch
        val cm = getSystemService(android.content.ClipboardManager::class.java)
        cm?.setPrimaryClip(android.content.ClipData.newPlainText(getString(R.string.app_name), text))
    }

    /**
     * The selection as plain text, read while the ActionMode is still open: finishing the mode clears the
     * WebView selection, which is why every caller takes its `done` and closes the menu afterwards.
     */
    private suspend fun selectionText(): String? = nav
        ?.let { n -> runCatching { n.currentSelection() }.getOrNull()?.locator?.text?.highlight }
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /** Share hands the quote to the system chooser as plain text. Kairn never picks the app itself. */
    private fun shareSelection(done: () -> Unit) = lifecycleScope.launch {
        val text = selectionText()
        runCatching { nav?.clearSelection() }
        done()
        if (text == null) return@launch
        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, text)
        runCatching { startActivity(android.content.Intent.createChooser(send, getString(R.string.s_share_selection))) }
    }

    /**
     * Look up hands the word to whatever dictionary the reader has, through ACTION_PROCESS_TEXT: no dictionary
     * is bundled, nothing is sent anywhere by Kairn, and an app with no dictionary installed says so.
     */
    private fun lookUpSelection(done: () -> Unit) = lifecycleScope.launch {
        val text = selectionText()?.replace(Regex("\\s+"), " ")?.take(64)
        runCatching { nav?.clearSelection() }
        done()
        if (text == null) return@launch
        val process = android.content.Intent(android.content.Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, text)
            .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        // resolveActivity needs the <queries> entry in the manifest on Android 11+, which the manifest has.
        if (packageManager.resolveActivity(process, 0) == null) {
            toast.show(getString(R.string.s_no_dictionary_app))
            return@launch
        }
        runCatching { startActivity(android.content.Intent.createChooser(process, getString(R.string.s_look_up))) }
    }

    /** A-02: add a highlight for the current selection. [done] runs once the mark is saved. */
    private fun highlightSelection(color: Int, done: () -> Unit = {}) = lifecycleScope.launch {
        val n = nav ?: return@launch
        val sel = runCatching { n.currentSelection() }.getOrNull() ?: return@launch
        addMarkTo(Mark(UUID.randomUUID().toString(), "highlight", color, sel.locator.text.highlight ?: "", "", sel.locator.toJSON().toString(), System.currentTimeMillis()))
        n.clearSelection()
        done()
    }

    /** Returns whether a mark was actually written, so the toast cannot announce a failed write. */
    private fun addMark(kind: String, color: Int, onDone: (Boolean) -> Unit = {}) = lifecycleScope.launch {
        val n = nav ?: return@launch onDone(false)
        if (kind == "bookmark") {
            val loc = n.currentLocator.value
            addMarkTo(Mark(UUID.randomUUID().toString(), kind, color, loc.title ?: "", "", loc.toJSON().toString(), System.currentTimeMillis()))
            onDone(true)
        } else {
            val sel = runCatching { n.currentSelection() }.getOrNull() ?: return@launch onDone(false)   // the other two sites guard this experimental API
            addMarkTo(Mark(UUID.randomUUID().toString(), kind, color, sel.locator.text.highlight ?: "", "", sel.locator.toJSON().toString(), System.currentTimeMillis()))
            n.clearSelection()
            onDone(true)
        }
    }
    private fun addMarkTo(m: Mark) = writer.addMark(m)

    /**
     * A-02: "Note" on a selection. The selection has to be read while the ActionMode is still open
     * (finishing it clears the WebView selection), so [done] closes the menu after the quote is captured.
     */
    private fun startNote(done: () -> Unit) = lifecycleScope.launch {
        val n = nav
        val sel = n?.let { runCatching { it.currentSelection() }.getOrNull() }
        if (sel != null) {
            ui.noteDraft = NoteTarget(sel.locator.text.highlight.orEmpty(), sel.locator.toJSON().toString())
            n.clearSelection()
        }
        done()      // the menu must close even when the selection could not be read
    }

    // ---- ReaderActions: the writes and the navigator, reached from the screen ----

    /** A mark is stored with its colour, so it takes the accent in force when it is made and keeps it afterwards. */
    private fun accentArgb(): Int {
        val s = app.store.settings.value
        val cover = if (s.accent == Accent.MATCH) app.store.get(bookId)?.let { CoverAccent.of(this, app.store, it) } else null
        return accentPalette(s.accent, cover).color.toArgb()
    }

    /** Notes carry no colour of their own; mint is the colour the Notes list draws for them. */
    override fun saveNote(target: NoteTarget, text: String) {
        addMarkTo(Mark(UUID.randomUUID().toString(), "note", accentArgb(), target.quote, text, target.locator, System.currentTimeMillis()))
        ui.noteDraft = null
        toast.show(getString(R.string.toast_note_saved))
    }

    /** Deleting an annotation is one tap, so it comes with a five-second Undo that puts it back. */
    override fun deleteMark(m: Mark) {
        writer.deleteMark(m)
        val what = getString(when (m.kind) { "note" -> R.string.kind_note; "bookmark" -> R.string.kind_bookmark; else -> R.string.kind_highlight })
        toast.show(getString(R.string.toast_deleted, what), getString(R.string.toast_undo)) { writer.restoreMark(m) }
    }

    override fun updateNote(id: String, text: String) = writer.updateNote(id, text)

    override fun deleteBook() = writer.removeBook()

    /**
     * One bookmark per chapter: the top-bar button bookmarks the chapter you are in, and pressing it
     * again removes every bookmark in that chapter.
     */
    override fun toggleBookmark(bookmarked: Boolean) {
        val h = ui.chapterHref ?: return
        if (!bookmarked) {
            val added = getString(R.string.toast_bookmark_added)
            addMark("bookmark", accentArgb()) { ok -> if (ok) toast.show(added) }
        } else {
            writer.removeBookmarksIn(h, ::markHref)
            toast.show(getString(R.string.toast_bookmark_removed))
        }
    }

    /** Play / pause / resume the chapter being read aloud (or read from the current position). */
    // ---- read aloud (R-14) ----
    // The policy lives in ReaderSpeech. What stays here is what needs this Activity: the sleep timer's toasts
    // and delay, and the foreground service that keeps the process alive while the screen is off.
    private val speech by lazy {
        ReaderSpeech(
            context = this,
            ui = ui,
            navigator = { nav },
            publication = { pub },
            positionsByHref = { positionsByHref },
            scope = lifecycleScope,
            toast = { res -> Toast.makeText(this, getString(res), Toast.LENGTH_LONG).show() },
            endOfChapterTimer = { if (ui.speech.sleepChoice < 0) { endSleep(); true } else false },
            cancelSleepTimer = { sleepJob?.cancel(); sleepJob = null; ui.speech.sleepChoice = 0 },
            cast = { ui.speech.cast },
            onSpeakers = { names -> ui.speech.castSpeakers = names },
        )
    }

    override fun toggleTts() {
        askToNotify()
        speech.toggle()
    }

    // The cast is this book's, saved beside its position. A change is heard at once if it is speaking.
    override fun setCastEnabled(on: Boolean) {
        ui.speech.cast = ui.speech.cast.copy(enabled = on)
        app.store.saveCast(bookId, ui.speech.cast)
        speech.setCast()
        Log.i("KairnPerf", "tts cast ${if (on) "on" else "off"} for ${ui.speech.castSpeakers.size} speakers")
    }

    override fun setCastVoice(speaker: String, slot: Int) {
        ui.speech.cast = ui.speech.cast.withVoice(speaker, slot)
        app.store.saveCast(bookId, ui.speech.cast)
        speech.setCast()
    }

    override fun previewVoice(slot: Int) = speech.previewVoice(slot)

    override fun stopTts() = speech.stop()

    /** A lock-screen or headset "next": the page turn carries the voice with it, through the locator collector. */
    private fun chapterStep(step: Int) {
        if (step > 0) nav?.goForward(true) else nav?.goBackward(true)
    }

    override fun setSpeechRate(rate: Float) {
        updatePrefs(ui.prefs.copy(speechRate = rate.coerceIn(0.6f, 2f)))
        speech.setRate(ui.prefs.speechRate)
    }

    @androidx.annotation.VisibleForTesting
    internal fun followVoiceForTest(ratio: Float) = speech.followForTest(ratio)

    override fun goTo(l: Locator) { nav?.go(l, true); ui.sheet = ReaderSheet.NONE }

    /** R-07: non-animated jump, used to preload the chapter under a dragging slider. */
    override fun preload(l: Locator) { nav?.go(l, animated = false) }

    override fun setPrefs(p: ReaderPrefs) = updatePrefs(p)

    override fun resetPrefs() {
        // Back to inheriting: a stored copy would freeze today's defaults into this book for good.
        prefsTouched = false
        ui.prefs = app.store.settings.value.defaults
        applyPrefs()
        writer.clearPrefs()
    }

    /**
     * R-10 is per book, but taste is not: one button after the sliders that copies what this book looks like onto
     * every other book, so a reader who has just got the page right does not have to do it nine more times.
     */
    override fun applyPrefsToAll() {
        prefsTouched = true
        writer.savePrefs(ui.prefs)
        app.store.applyPrefsToAll(ui.prefs)
        toast.show(getString(R.string.s_applied_to_every_book))
    }

    override fun exportNotes() { exportNotesLauncher.launch("${ui.bookTitle.take(40)}-notes.md") }

    override fun close() = finish()

    /**
     * R-03: whether the current chapter is longer than the screen, which decides what a tap in scroll mode
     * does. That only changes when the chapter, the scroll mode or the layout settings change, so this is
     */
    private fun startScrollWatcher(n: EpubNavigatorFragment) = lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { Triple(ui.prefs.scroll, ui.chapterHref, ui.prefs) }.collectLatest { (scrolling, href, _) ->
                if (!scrolling || href == null) return@collectLatest
                delay(600)          // let the new chapter lay out before measuring it
                pollScroll(n)
            }
        }
    }

    private suspend fun pollScroll(n: EpubNavigatorFragment) {
        // Use the navigator's evaluateJavascript(); a view-tree walk for a WebView could sample a
        // neighbouring chapter the pager has preloaded, and holds a strong reference on the Activity.
        val raw = runCatching {
            n.evaluateJavascript(
                "Math.round(window.scrollY)+','+Math.max(document.documentElement.scrollHeight,document.body?document.body.scrollHeight:0)+','+window.innerHeight",
            )
        }.getOrNull() ?: return
        val p = raw.trim('"').split(',')
        if (p.size != 3) return
        val y = p[0].toDoubleOrNull() ?: return
        val sh = p[1].toDoubleOrNull() ?: return
        val ih = p[2].toDoubleOrNull() ?: return
        // Sets canScrollChapter, which the tap handler reads. It never advances the chapter by itself.
        canScrollChapter = sh > ih + 4
        if (y > 0 && !loggedScroll) {
            loggedScroll = true
            android.util.Log.i("Kairn", "scroll JS works: y=$y sh=$sh ih=$ih")
        }
    }

    /** R-07: real chapter length (word count), so the time left is an honest estimate, not a guess. */
    private fun loadChapterWords(loc: Locator) = lifecycleScope.launch {
        val p = pub ?: return@launch
        val href = loc.href.toString()
        val words = withContext(Dispatchers.IO) {          // reads + tokenises a whole chapter: not for the UI thread
            runCatching { p.content(loc)?.text() }.getOrNull()?.let { t ->
                t.trim().split(wordSplit).count { w -> w.any { it.isLetterOrDigit() } }
            }
        }
        // Feed the book-wide pace once per chapter. A result for a chapter we already left still counts:
        // it is a real measurement, and the pace is about the book, not about where the reader is now.
        if (words != null) {
            if (href == ui.chapterHref) ui.chapterWords = words      // the chapter on screen, for its own time left
            val positionsHere = positionsPerHref[href] ?: 0
            // positions() lands AFTER the first chapter is read, so hold the word count until it does
            // instead of measuring against zero (which silently dropped the chapter for good).
            if (positionsHere < ReaderLogic.MIN_CHAPTER_POSITIONS) pendingChapter = href to words
            else if (measuredChapters.add(href)) ui.pace = ui.pace.add(words, positionsHere)
        }
    }

    /** A chapter read before positions() finished, waiting for its share of the book. */
    private var pendingChapter: Pair<String, Int>? = null

    private fun measurePending() {
        val pending = pendingChapter ?: return
        val positionsHere = positionsPerHref[pending.first] ?: return
        if (positionsHere < ReaderLogic.MIN_CHAPTER_POSITIONS) return
        pendingChapter = null
        if (measuredChapters.add(pending.first)) ui.pace = ui.pace.add(pending.second, positionsHere)
    }

    /** The live iterator of the current query, so "show more" pulls the next page instead of rescanning. */
    @Volatile private var searchIter: SearchIterator? = null

    /** Which query is current. A scan that started under an older one must not publish its iterator. */
    @Volatile private var searchToken = 0

    private fun closeSearch() {
        val it = searchIter ?: return
        searchIter = null
        runCatching { it.close() }
    }

    /** One search at a time: typing cancels the previous query so results cannot land out of order. */
    override fun search(q: String) {
        searchJob?.cancel()
        closeSearch()
        val token = ++searchToken
        ui.search.query = q
        ui.search.results = emptyList()
        ui.search.moreAvailable = false
        if (q.length < 3) { ui.search.busy = false; return }
        searchJob = lifecycleScope.launch {
            delay(250)
            val p = pub ?: return@launch
            ui.search.busy = true
            // Publication.search() walks the whole book: on the main dispatcher it freezes the reader
            // for as long as the scan takes. The iterator is created and pulled off the UI thread.
            val page = withContext(Dispatchers.IO) {
                runCatching {
                    val iter = p.search(q) ?: return@runCatching emptyList<Locator>() to false
                    // The scan walks the whole book, which takes long enough for a second query to start. If one
                    // did, our iterator is nobody's: closing it here is the difference between a leak and a
                    // working "show more" on the query he is actually typing.
                    if (token != searchToken) { runCatching { iter.close() }; return@runCatching emptyList<Locator>() to false }
                    searchIter = iter
                    pull(iter, PAGE_SIZE)
                }.getOrNull()
            }
            ui.search.busy = false
            if (page == null) return@launch
            ui.search.results = page.first
            ui.search.moreAvailable = page.second
        }
    }

    /** "Show more": the next page from the SAME iterator, not a fresh scan of the whole book. */
    override fun searchMore() {
        val iter = searchIter ?: return
        if (ui.search.busy || ui.search.query.length < 3) return
        searchJob = lifecycleScope.launch {
            ui.search.busy = true
            val page = withContext(Dispatchers.IO) { runCatching { pull(iter, PAGE_SIZE) }.getOrNull() }
            ui.search.busy = false
            if (page == null) return@launch
            ui.search.results = ui.search.results + page.first
            ui.search.moreAvailable = page.second
        }
    }

    /**
     * Pulls up to [want] hits. Second = whether the page came back FULL, which is the only evidence that
     * more hits may exist (a short page is the end of the book, not a cap).
     * Bounded by collections as well as hits: an iterator answering with empty pages must not spin.
     */
    private suspend fun pull(iter: SearchIterator, want: Int): Pair<List<Locator>, Boolean> {
        val out = mutableListOf<Locator>()
        var rounds = 0
        while (out.size < want && rounds < 64) {
            rounds++
            val page = iter.next().getOrNull() ?: return out to false    // Try<LocatorCollection, SearchError>
            if (page.locators.isEmpty()) continue
            out += page.locators
        }
        return out to (out.size >= want)
    }

}
