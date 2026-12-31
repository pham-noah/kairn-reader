# Kairn — implementation status and engineering notes

The product description lives in [README.md](README.md). This file is the technical side: what is built
against which spec item, what is not, and the things that will bite anyone touching the code.

## What is built, by spec ID

| Built | ID |
|---|---|
| EPUB open + render via Readium | R-01 |
| Page / scroll mode | R-03 |
| Font size, line + paragraph spacing, margins, justify, hyphenation (live) | R-04 (partly) |
| Typeface: the publication's own, the bundled Literata / Manrope / Libron, or system serif, sans or mono | R-04 (partly) |
| Custom page and ink pair, laid over any theme, per book | R-05 |
| Light / sepia / grey / dark / true black, dark default, follow-system option | R-05, DEC-4 |
| Warm-light overlay and in-app brightness (system settings untouched) | R-06 |
| Tap zones (reading-direction aware), volume keys, chapter list, progress slider | R-07 (partly) |
| Footnote pop-up, "jump back" chip | R-08 |
| Position saved continuously and on pause, restored on open | R-09 |
| Per-book reading settings | R-10 |
| Full-screen, keep-screen-on | R-11 |
| Watched folders (per-folder switch), missing-not-removed, picker import, "Open with" | L-01, L-02, L-03, L-05 |
| Auto-detect: sweeps the device for EPUBs, like Lithium (settings toggle) | L-01 |
| Whole-book time left, fine-grained seek (by position, real word-count estimate) | R-07 |
| Reading speed setting, so the time left uses your own pace | R-07 |
| Auto scroll at a per-book speed; holds still while a finger is on the page | R-03 |
| Read aloud: the chapter on screen from where you are, pause and resume, speed, on into the next chapter | — |
| Two-page column mode (per book, tablet width only) | R-14 |
| Covers + metadata from the file; edit title/author | L-06 |
| Grid/list, search, sort; search over titles and over the text inside every book | L-07 |
| Collections, tags, status; rename and delete a collection or a tag | L-08 |
| Highlights (six colours), notes (written and edited), bookmarks, per-book list with jump, undo on delete, Markdown export | A-01, A-02, A-03 |
| Full-text search in book, a page of results at a time | S-01 |
| Backup (one zip, optional book files) and restore (safety copy, merge or replace) | DS-01, DEC-12 |
| Bad/missing file messages, never a crash | N-04 |
| Wi-Fi transfer: a LAN-only upload page, running only while its screen is open | L-04 |
| Share a passage, and look a word up in the reader's own dictionary app | A-04 |
| Sleep timer for read aloud: 15/30/45 minutes, or the end of the chapter | R-15 |
| "Continue reading" shelf: the last eight books, newest first | L-09 |
| Reading record: minutes a day, a streak, the finished count, in `stats.json` | DS-02 |
| Kindle `My Clippings.txt` import, each quote placed by searching the book | DS-03 |
| Update check, APK download and hand-off to the system installer | DS-04 |
| Read aloud with the screen off, behind a media-playback foreground service | R-15 |
| Automatic backup on a schedule into a chosen folder, newest few kept | DS-01 |
| Search cache: book text dumped once, repeat searches grep disk | S-01 |
| No analytics, no crash reporting, all data in open JSON | N-01..N-02, DEC-8 |
| Series from the OPF (Calibre's meta and EPUB 3's collection), and a Series sort | L-06 |
| About this book: description, publisher, date, language, size, and its actions | L-06 |
| Character voices in read aloud: one voice per name, narrator for everything unclear | R-15 |
| OPDS catalog browsing and download into the library | L-04 |

## Not built yet

R-12 vertical text verification (partly) · a bundled dictionary *card* (DEC-13: the selection menu hands the
word to a dictionary app instead) · all v1.x items (X-01…X-20). Bundled Manrope + Literata (OFL, licence texts
in `licences/`) and the signed minified release path both exist; F-Droid supplies its own signature.

## Dropped, not deferred: image zoom and custom fonts

Both were dropped at 1.0.0 rather than carried as plans, because both were tried and measured and neither
can be made to hold. The knowledge stays here so nobody spends the week again:

- **Image zoom (was R-13).** Readium 3.0.0 has no zoom, so it means scaling the page and hit-testing which
  picture was touched. `evaluateJavascript` must be called on the MAIN dispatcher (on IO it throws and looks
  exactly like "no image found"); `TapEvent` carries only a `PointF`; `toDataURL` throws on a tainted canvas,
  which is what Readium's internal scheme gives you; and `elementsFromPoint` returned the image in one run and
  an empty `src` in the next at the same point. The instability, not the lookup, is the blocker.
- **Custom font files (was R-04).** Readium 3.0.0 keeps `FontFamilyDeclaration`, `FontFaceDeclaration` and
  `FontFaceSource` internal, so an app cannot declare an `@font-face` through the API. The only route is a
  `<style>` injected per resource through `evaluateJavascript`, which re-injects on every chapter change and
  shows a flash of unstyled text. Not worth the trade against three bundled typefaces.

## DS-03: Kindle clippings are placed by search, not by location

A Kindle "Location 631-633" points into a Kindle rendering of the file and means nothing inside the EPUB -
Readium would put the highlight on whatever text happens to sit at that progression, which for a different
edition is a different paragraph. So [ClippingImport](Kairn/app/src/main/java/app/kairn/data/ClippingImport.kt)
runs the reader's own `Publication.search()` per clipping, longest query first (60 chars, then 30, then 15),
and the first hit's locator becomes the mark's locator. A quote that is not found is counted and NOT placed:
an imported highlight on the wrong page is worse than one that did not arrive.

Costs, measured rather than assumed: one book open plus up to three searches per clipping, all on
`Dispatchers.IO`, with `(done, total)` reported as it goes. Deduplication is by normalised quote, so running
the same file twice adds nothing. Author matching is token-based because Kindle writes "Le Guin, Ursula K."
where an EPUB says "Ursula K. Le Guin" - an in-order substring test rejects the right book, which is exactly
what the first test run showed.

## DS-04: the update check is the only request Kairn makes on its own

`data/Update.kt` asks `api.github.com/repos/pham-noah/kairn-reader/releases/latest`, compares the tag against
`versionName` numerically (a string compare puts 0.10.0 before 0.9.0), picks the arm64 APK when the release
has one, then downloads into `cacheDir/updates` and accepts the file only when the byte count matches the
asset's published size. Installation is `ACTION_VIEW` on a FileProvider URI: Android's own installer shows
the prompt, and the app never installs anything silently.

Three consequences worth keeping in mind:

- `look()` returns Found / Current / Failed, because "you are up to date" is a different answer from "could
  not reach GitHub" and the sheet must not say the first when it means the second.
- The check runs at most once a day (`AppSettings.lastUpdateCheck`), 2.5 s after the library has loaded so it
  never delays the first paint, and offers a new release as a toast with an action - not a sheet over the
  library. The manual check in Settings opens the sheet.
- F-Droid forbids an app that updates itself. `res/values/bools.xml` carries `self_update`; a store build sets
  it false and the check, the rows and the toast all disappear - there is no request to switch off.

## R-15: the sleep timer belongs to the voice

`ReaderUiState.sleepChoice` is the single source: 0 = off, a positive number = minutes, -1 = end of chapter.
The Activity owns one coroutine for the countdown and one rule that matters - `advanceWithTts()` checks it
BEFORE paging into the next chapter, because a chapter that ends while the timer says "end of chapter" must
stop, not carry on. Stopping the voice by hand clears the timer, so a chip can never promise to stop
something that is already stopped.

## R-04 custom font import is blocked by Readium 3.0.0, not by effort

`EpubNavigatorFragment.Configuration.fontFamilyDeclarations` exists, and `EpubPreferences.fontFamily` takes a
`FontFamily` (a value class over String, which is why javap shows it as a String). But
`FontFamilyDeclaration`, `FontFaceDeclaration` and `FontFaceSource` are all **internal** in 3.0.0 - the
constructors are in the bytecode and the Kotlin compiler refuses them ("Cannot access 'data class ...' it is
internal"). So an app cannot declare its own @font-face through the API. The only route left is injecting a
`<style>` with `evaluateJavascript` on every chapter load, which means re-injecting on each chapter change and
accepting a flash of unstyled text. Do not start R-04 without choosing that route first.

## R-12 RTL: verified, with one caveat about test books

Verified on an emulator with a 7,200-word Arabic EPUB (`dir="rtl"`, `page-progression-direction="rtl"`):
it opens and renders right-to-left, `rtl` is read from `metadata.readingProgression`, and the tap zones honour
the direction - the LEFT edge goes FORWARD (30 min -> 28 -> 26 -> 24 across taps) while the same edge goes
backward in an LTR book (where the right edge pages forward: 5 h 25 -> 5 h 24 -> 5 h 22).

The caveat worth remembering: a test book whose text is one sentence repeated compresses ~27x, so Readium
reported THREE positions for the whole thing and NO tap appeared to page. That looked like a real RTL bug and
was an artefact of the fixture. Build RTL fixtures from a varied word pool - then you see 15 positions and the
pages turn. Still unverified: vertical text (not built) and two-page/scroll mode under RTL.

## R-13 image zoom: two attempts, not shipped, and what is now proven

The feature is NOT in the tree. Both attempts ran on a device; neither could be confirmed, and the second one
was not even reproducible. Start the next attempt from these facts, all measured rather than assumed:

- **`EpubNavigatorFragment.evaluateJavascript` must be called on the MAIN dispatcher.** Wrapped in
  `withContext(Dispatchers.IO)` it throws and returns `null` - which looked exactly like "the DOM found no
  image" for two full build cycles. The scroll poll never left the main thread either.
- `TapEvent` carries only a `PointF`; the navigator API has no image information.
- The canvas trick is a dead end: `toDataURL` throws on a tainted canvas, which is what an image served from
  Readium's internal scheme gives you.
- `document.elementFromPoint(x, y)` returns the PARAGRAPH box for an inline image; `closest('img')` only
  climbs ancestors and can never find a picture inside a `<p>`. `document.elementsFromPoint` DOES return the
  stack (`tags: img|p|body|html` in the probe) - but in the next identical run, at the same point, it
  returned no `img` at all, and when it did the element had an EMPTY `src` (`any:1`, `nw:0`). So the hit test
  is not stable across a restored reading position and image load timing. That instability is the real
  blocker, not the lookup mechanism.
- The bytes should come from the publication, not the DOM: `Url(imgSrc)` + `publication.get(url)` +
  `read(LongRange(0, size - 1))`, the same path the word counter uses.
- Fixtures: build the picture with bright, asymmetric content. A dark-mode screenshot used as the book's image
  is indistinguishable from the reader's own black page, which cost a cycle.

## Audit items closed by measurement, not by opinion

- **Compose skippability** (`app/build/compose_compiler/app_debug-composables.csv`, from a full Kotlin
  recompile - an incremental build only reports the files it recompiled, so delete `app/build/kotlin-classes`
  and `app/build/compose_compiler` first): **47 of 50 composables are skippable**. The three that are not are
  `Header` (a local function inside LibraryScreen), `<get-glass>` (a property getter) and `ambientWash` (a
  Modifier factory) - none of them a component with parameters to compare. The "Header cannot skip" item in
  the old audit is therefore a non-issue, and there is nothing left to win here.
- **N-05, strings**: every UI string is a resource; counts are plurals; the reader chrome, search states,
  settings groups, sort/status labels, add-books states and onboarding are all covered.
- **R-12, RTL**: verified on a device with a real Arabic EPUB - it renders right-to-left and the LEFT edge
  pages forward (30 -> 28 -> 26 -> 24 min), while an LTR book pages forward on the right edge.
- **Dead affordances**: the About sheet no longer advertises dictionary licences for a feature that does not
  exist. Settings' language row is no longer dead either: it lists the six shipped locales, switches the app
  in place, and keeps the choice across a restart, with "System" handing control back to the phone.

## Verifying UI on the emulator: what does NOT work (measured 2026-10-27)

Text-driven UI checks against the reader are unreliable on this AVD, which is why three UI features were
reverted rather than shipped:

- `adb shell input text "..."` puts roughly TWO characters into the reader's search field and then stops;
  `adb shell input keyevent 48/36/33` does not reach it at all. The sheet's EditText loses IME focus after the
  first keystroke, so the field never reaches the three characters a search needs.
- The Compose-test route bypasses the IME and DOES compile, but it needs three things that are easy to get
  wrong: `androidTestImplementation(composeBom)` (the BOM in `implementation` does NOT version the test
  artifacts - "Could not find androidx.compose.ui:ui-test-junit4:."), `androidx.compose.ui:ui-test-junit4` plus
  `debugImplementation("androidx.compose.ui:ui-test-manifest")`, and a `Locator` for the fixture needs
  `mediaType = MediaType.XHTML` because that parameter is NON-null ("Null cannot be a value of a non-null type
  MediaType").
- **CORRECTION:** the "Starting 0 tests ... Instrumentation run failed due to Process crashed" that ended that
  attempt is ENVIRONMENTAL, not the Compose library. It reproduces on the plain suite too: `connectedDebugAndroidTest`
  run against an AVD that has just had the app uninstalled fails at discovery, while
  `adb shell am instrument -w app.kairn.test/androidx.test.runner.AndroidJUnitRunner` on the same build answers
  `OK (6 tests)` in 17 s. Installing both APKs once (`adb install -r app-debug.apk` then
  `app-debug-androidTest.apk`) and re-running Gradle then gives 6/6 too. So the Compose test route was never
  proven broken. Retried with the prerequisites above: `SearchSheetTest` passes and the chapter-labelled search
  results are SHIPPED, guarded by that test. The suite was 8 device tests at that point.

## Test counts, and the two hops that were unproven (measured 2026-11-04)

116 JVM tests in 14 classes (`./gradlew :app:testDebugUnitTest`), 49 on-device tests on the `neotube` AVD
(`adb shell am instrument -w app.kairn.test/androidx.test.runner.AndroidJUnitRunner` answered
`OK (49 tests)` in 162 s), lint 0 errors and 11 warnings. Every other count in this file belongs to the
release it sits under - 86 JVM / 36 device at 0.8.4, 27 device tests at 0.8.0, 8 before that - and is
history, not today's number.

**Auto-backup is proven end to end now.** It was the one thing compiled and reviewed but never observed
writing, because a SAF tree cannot be granted from adb. It can be granted from the UI, so it was:
`Download/KairnBackups` created in the picker, "Use this folder" accepted, permission allowed. Then:

- the grant wrote a zip on the spot - `kairn-auto-20261104-1451.zip`, 3 420 bytes - and stored
  `autoBackupFolder` as `content://com.android.externalstorage.documents/tree/primary%3ADownload%2FKairnBackups`;
- the zip is a real backup: nine entries, four book records and three positions, `settings.json` and its
  `.bak`, and no book files - which is what `includeBookFiles = false` means for an automatic one;
- the scheduled path runs by itself: with `lastAutoBackup` forced to 0, the next launch logged
  `KairnPerf: auto backup written` and wrote a second zip, `kairn-auto-20261104-1452.zip`;
- **prune works against a real provider.** Five dummy `kairn-auto-*` files and one real zip were in the
  folder; after the run wrote its zip, exactly three remained - the new one, the earlier real one and the
  newest dummy - so the four oldest were deleted through SAF. Every file there carried the prefix, so the
  "only ours" half of prune is still proven at unit level (`staleBackups`) rather than on a device;
- `lastAutoBackup`, `lastBackup` and `lastBackupName` all moved with it.

Not covered: a vendor SAF provider (the emulator's ExternalStorageProvider is the same code path, not the same
implementation), and a tree whose grant was revoked or whose folder was moved underneath it.

## The device suite has been mutation-checked

All 18 device tests passed on their first run, which is exactly when to distrust them. (That was the count at
the time; it is 49 now and the same rule applies.) Three behaviours were
broken on purpose, in one build, and the suite was run (mutation testing):

| broken on purpose | test that caught it |
|---|---|
| the search sheet stops printing the chapter name | `SearchSheetTest.a_result_names_the_chapter_it_is_in` |
| the library's status filter ignores `b.status` | `LibraryScreenTest.the_status_filter_keeps_only_the_matching_books` |
| the Two-pages segment writes `twoPage = it == 0` | `DisplaySheetTest.choosing_two_pages_emits_a_pref_with_two_pages` |

Result: `Tests run: 18, Failures: 3` - exactly those three, nothing else, and every other test still passed.
The mutations were reverted and the suite is `OK (18 tests)` again. Repeat this after adding tests: a test that
cannot fail is worse than no test, and a green suite on the first attempt proves nothing on its own.

## The 0.8.0 device tests were mutation-checked too

Three tests were added for the new surfaces and run on the emulator: `ContinueShelfTest` (a book being read
appears twice - shelf and grid - while a never-opened book appears once), `StatsSheetTest` (today, the week
and the streak are three different sums of the same map, so a swapped pair cannot pass) and
`ClippingImportDeviceTest`, which imports into a REAL EPUB and asserts the mark's href is the chapter the
quote is actually in.

Two behaviours were broken on purpose in one build - placement returning null, and the dedupe disabled - and
the suite answered `Tests run: 3, Failures: 2`, exactly the placement and re-import tests, with the
unmatched-book test still green. Reverted, the suite is `OK (27 tests)`.

Two traps that cost a run each: a `.txt`-less fixture lives in the TEST APK's assets, so `targetContext.assets`
answers FileNotFoundException and `InstrumentationRegistry.getInstrumentation().context.assets` is the one
that works; and `addBook` takes the title from the EPUB's metadata, not from the name it was imported under,
so a clipping has to be matched against `store.books.value.single().title` rather than the fixture's filename.

## Features added 2026-10-27 (the nine-item batch)

- **Selection mode does more than file books**: the bar also marks the picked books finished and removes them
  (behind a confirm dialog - a mis-tap would take the notes with it).
- **Sort has a direction**: an arrow beside the sort label reverses whatever the natural order of that sort is.
- **Collections are one tap from the library**: a chip row of every collection in the header sets the shelf
  filter (`onShelf`, which replaced `onClearShelf` in `LibraryScreen`'s signature).
- **Search has a scope**: "This chapter only" filters hits to the resource you are reading. It is a client-side
  `href` filter, not a second search.
- **Tap the time left** to switch between whole-book and chapter remaining (`ReaderLogic.minutesLeftInChapter`,
  from the chapter's own word count and its `locations.progression`).
- **Notes can be searched and sorted by position** instead of by date created: reading order is what reviewing a
  book wants.
- **The progress slider is labelled for TalkBack** (`KSlider(description, stateText)`); it announced nothing before.
- **A backup nudge** appears in the library when the last backup is over 30 days old, and "Later" is stored in
  `AppSettings.lastNudge` so it does not nag.

## Known gaps — read these before trusting the list above

- **N-05 is done.** Every user-facing UI string resolves through `res/values/strings.xml` (~290 entries,
  10 `<plurals>`), including the reader chrome, the search states, the settings group titles and the
  selection menu. Three things are deliberately NOT resources: a book's stored fallback title, the HTML
  upload page the Wi-Fi server serves, and the highlight palette names in `Tokens.kt` (the menu labels
  them from resources, in palette order).
- **Notes are written from the selection menu.** Select text, tap Note, type. A note is a `Mark` with
  `kind = "note"`, so it lists, jumps, deletes (with a confirm) and exports like a highlight.
- **The manifest carries `INTERNET`** (L-04). A listening socket needs it. No network request is made at
  any point unless the user starts Wi-Fi transfer, and even then the app only listens — the browser on the
  computer is the client. The server is bound only while the Add books screen is open. `ACCESS_NETWORK_STATE`
  is separate and comes from `media3-exoplayer`, pulled in by Readium's navigator.
- **The transfer server is code-gated by default.** The address the phone shows carries a random four-digit
  segment (`/4821`); every other path answers 404. Turning "Require a code" off opens it to anything on the
  network that can reach the port. Either way it exists only while the Add books screen is open.
- **Fonts are bundled** (Manrope for the interface, Literata for book text), both variable, both OFL;
  licence texts in `licences/`. Readium still renders the book with its own font unless the app passes
  one, so book text uses Literata only where the reader draws it (the quote style and covers).
- **`ensureThumbs`** in `Library` backfills thumbnails for books that lack one. Import already writes a
  thumbnail, and a cell falls back to the full cover, so this is an optimisation for older records, not a
  correctness path.

## Notes for anyone touching the reader (Readium Kotlin Toolkit 3.0.0)

Scroll-mode chapter flicks may only START on the book: the top/bottom bars are Compose content in the same
window, so an unfiltered `dispatchTouchEvent` swallowed a drag on the seek slider and paged a chapter
instead of seeking (`ReaderUiState.chromeTopPx` is the bar's top edge; nothing under it arms a swipe). The
sheets are their own Dialog window, so their sliders were never affected.

Verified against the real 3.0.0 artifacts, not from memory:

- `EpubPreferences(spread = Spread.ALWAYS)` **throws** on a reflowable EPUB. Two-page is
  `columnCount = ColumnCount.TWO` alone.
- `R2BasicWebView` overrides `onScrollChanged`, so `setOnScrollChangeListener` never fires and
  `WebView.getScrollY()` is always 0. Use `EpubNavigatorFragment.evaluateJavascript(...)` — the navigator
  exposes it as a suspend function; do not walk the view tree looking for a WebView.
- `Publication.positions()` is the slow part of opening a book and must run on `Dispatchers.IO`. So must
  the book parse in `ReadiumHelper.open`: neither `AssetRetriever` nor `PublicationOpener` switches
  dispatcher itself.
- A disk cache for positions was tried once, removed for being slower than recomputing, and put back in
  0.8.5 with the cost measured rather than assumed. On the emulator, `Long Test`: first open measured
  `positions n=24 3791ms` and wrote a 415-byte file; the next open logged `positions n=24 cached` and
  `openBook` fell from 1904 ms to 649 ms. On a real Gutenberg book (Frankenstein, 78 201 words): first open
  measured `positions n=212 3359ms` into a 2.7 KB file, the second logged `n=212 cached` with `openBook`
  1001 ms against 1440 ms, and dragging the progress slider to ~65% saved position 133 of 212 at
  `totalProgression 0.6226` - so the restored locators navigate, they are not just counts. A garbage file in the cache slot falls back to measuring, opens
  normally, and is rewritten — the failure mode is slow, not broken. What the earlier attempt did
  differently is not recorded; if a real device ever measures the cached path slower, delete
  `PositionsCache` and the `FORMAT` constant is enough to retire every stored list.
- `EpubNavigatorFragment.Listener` requires `onExternalLinkActivated`.
- Readium's `TextAlign` and `Color` clash with Compose's; alias both imports.
- `Metadata.readingProgression` is the current property; `effectiveReadingProgression` is deprecated.
- `Publication.search()` returns a non-null `SearchIterator` yielding `Try<LocatorCollection>`.
- The selection menu: Readium delegates the whole `ActionMode`, so implement `onCreateActionMode`
  yourself — the platform's Copy is not added for you, and the mode must stay open until
  `currentSelection()` has been read.

## Performance work already done

- Store writes queue onto a single serialised IO executor; the public API stays non-suspending and an
  unchanged record is not rewritten.
- The library read at startup is a suspend `load()` on IO, behind an `awaitLoaded()` gate that
  `addBook`, `scan` and the reader all wait on — without the gate a cold import could overwrite a known
  book's record.
- `savePosition` debounces the disk write while updating the UI immediately.
- Search pages off ONE live iterator: "show more" pulls the next 100 hits instead of rescanning the book,
  so page five does not cost five full walks.
- The time left is the book's own word count, measured ONCE AT IMPORT: `Library.addBook` calls
  `ReadiumHelper.countWords`, one byte pass per chapter over the raw XHTML (`data/Words.kt` skips anything
  between `<` and `>`), and the number is stored in the book record. Every open after that is instant and
  exact, and there is no words-per-position ratio anywhere.
  WHY NO RATIO: Readium's position count is `ArchiveProperties.entryLength / 1024` (ceil'd), and for a
  normal EPUB that entry length behaves like the COMPRESSED size - an Arabic test book of 82 KB of XHTML
  compressed to a 3 KB file and reported THREE positions for the whole book. Compression ratio varies per
  chapter, so positions are not proportional to text, and any ratio built on them is noise. A record
  imported before this existed has `words = 0` and is counted once on first open (`KairnPerf: words=...
  (counted on open)`), then cached.
- The ambient wash and the glass shadows are built in `drawWithCache`; the glass avoids
  `Modifier.shadow` so a card does not get its own offscreen render node.
- Covers are cached in kilobytes against the heap, decoded with `inSampleSize` to ~384 px, and the grid
  points at a pre-scaled 320 px thumbnail.
- Compose stability is verified from the compiler report, not by eye:
  `app/build/compose_compiler/app_debug-composables.txt`.

Benchmark variants are not built by `assembleDebug` / `assembleRelease`:

    :app:assembleBenchmark                     the non-debuggable app the benchmarks measure
    :benchmark:assembleBenchmark               the benchmark APK
    :benchmark:connectedBenchmarkAndroidTest   requires a connected device

## Where the code is

    data/    Models (JSON round-trip), Store (single writer + StateFlows), Library (import, scan,
             content-hash ids), ReadiumHelper (thin Readium wrapper), Backup (zip, validate, merge)
    ui/      MainActivity, ReaderActivity (lifecycle, input, the fragment, search), ReaderSession (the open
             sequence: parse, positions, chapter titles, navigator factory and fonts), ReaderProgress (the
             save debounce), ReaderScreen (all reader UI from ReaderUiState), ReaderSheets, ReaderWriter,
             ReaderLogic, ReadiumSelection
    ui/kit/  Buttons, Controls, Surfaces, Navigation, Overlays, Cover
    ui/theme/ Tokens, Type, Surface (glass vs solid), KairnTheme
    ui/nav/  AppShell — the 3 tabs, overlays and system pickers
    ui/screens/ Library, Collections, Add books, Settings, Backup, Onboarding, Annotations

Tests live in `app/src/test` and run on the JVM (99): model round-trips, `Store`'s writer (coalescing,
delete-not-overtaken, flush, unchanged guards), the restore/merge path, the reader's chapter-title map and
save timing, and the save order in `ReaderProgress`.

`app/src/androidTest` holds 49 on-device tests, run with `:app:connectedDebugAndroidTest` on a phone or an
emulator (and, more reliably, `adb shell am instrument -w app.kairn.test/androidx.test.runner.AndroidJUnitRunner`
- see the verification note below): the store writing a record to a real filesystem and reading it back cold, a delete taking the
file and cover off the disk, the Wi-Fi server accepting an upload over a real socket, the code gate
answering 404 on a bare path, the reader's tap zones - the RIGHT edge pages forward in an LTR book while
the LEFT edge does in an RTL one, the search sheet rendering each hit's chapter title above its snippet, and
the Display sheet's per-book writes (choosing two pages emits `twoPage = true` and touches nothing else, the
reset action reaches its callback, the follow-system-brightness action only exists once a level was set, and
Columns is absent on a phone), and the library screen - the empty state instead of a blank grid, a stored book
reaching the grid with its author, the status filter keeping only matching books, a removal reaching the store
with the grid following, the selection bar finishing the books you picked, and the search sheet's chapter filter
reporting its toggle. The screen tests compose with `createComposeRule` over a real `Store` on a temp
directory, so no Activity, WebView or IME is involved - which matters, because adb input cannot type into the
real search field. asserted from the saved position the reader writes (not from the screen, and
not from `progress`, which is legitimately 0.0 at the start of a book - wait for the locator). They speak HTTP over a raw socket on purpose — the app's own policy refuses
cleartext (the phone only ever listens, the browser is the client) and that policy is enforced by the HTTP
stack, so an HTTP client in a test fails with "Cleartext HTTP traffic not permitted". CI has no device, so
it COMPILES the instrumented sources (`assembleDebugAndroidTest`) rather than running them.

## Follow-ups from testing 0.8.0 on the phone (2026-10-30, unreleased)

Three things Noah hit while testing, two of them built and verified the same day:

- **A finished book is not something to continue.** `LibraryScreen`'s shelf filter now excludes
  `Status.FINISHED` as well as missing and broken books. A finished book stays in the grid; it just stops
  asking to be picked up. Guarded by `ContinueShelfTest.a_finished_book_is_not_something_to_continue`, which
  was mutation-checked: with the filter removed it fails, reverted it passes.
- **Share and Look up are in the selection toolbar, not behind the three dots**, and each has its own switch
  under Settings > Reading (`shareSelection`, `lookupSelection`, both default on). Off means the menu item is
  never added. Seen on the device: the toolbar reads Copy, Note, Share, Look up, then the first colour swatch
  and an overflow for the rest.

## 0.8.1 (2026-10-30)

Released on GitHub as v0.8.1, versionCode 11, signed APK md5 490319efedd8e0eca358e1def51585a9
(5,194,116 bytes), asset downloaded after publishing and checked against that md5. Changes: a finished book
leaves Continue reading, Share and Look up move into the selection toolbar with their own Settings switches,
Settings > About credits the developer with a link to github.com/pham-noah, and the store copy reads plainly.

## 0.8.2 — released 2026-10-30

Tag v0.8.2, release at /releases/tag/v0.8.2, asset Kairn-release.apk 5,092,957 bytes, md5
efa97ac42ce0fc496b49c4b60c493410 (downloaded back after publishing and matched). Adds the "Kairn on GitHub"
row in About and is the first release signed with the dedicated key.

Releases were signed with the debug keystore, which is per-machine: any APK built elsewhere or after that
keystore was regenerated cannot install over the last one, so Android demands an uninstall, and the uninstall
takes filesDir with it — library, places, highlights, settings, folder grants. That is the whole reason the
phone needed a rescan after every update.

Now: a 4096-bit RSA release key, CN=Kairn / O=Noah Pham, valid 10,000 days, kept at
`C:\Users\Noah\Documents\Kairn-keys\kairn-release.jks` with its passwords in `keystore.properties` beside it.
`app/build.gradle.kts` reads that file from `../../Kairn-keys/` (or `KAIRN_KEYSTORE_PROPS`), and signs the
release build when it is present; without it the APK is unsigned, which is what CI and F-Droid want. `*.jks`,
`*.keystore` and `keystore.properties` are in .gitignore.

Verified: `app-release.apk` is signed by CN=Kairn (cert SHA-256 69086f40...), the old 0.8.1 carries d3a627ec...
so the two cannot replace each other — installing 0.8.2 over 0.8.1 on the emulator failed with
INSTALL_FAILED_UPDATE_INCOMPATIBLE, exactly as predicted, and a clean install then ran versionCode 12. That
uninstall is a one-time cost; from 0.8.2 on, updates land in place and keep the data.

## 0.8.3 — released 2026-10-30

Tag v0.8.3, versionCode 13, signed with the same CN=Kairn key as 0.8.2 (cert SHA-256 69086f40...), so it
installs in place over 0.8.2 and keeps filesDir. compileSdk/targetSdk 36, AGP 8.11.1, Kotlin 2.1.0.

What changed, and where the sharp edges are:

- **Read aloud with the screen off.** [SpeechService](Kairn/app/src/main/java/app/kairn/ui/SpeechService.kt) is a
  `mediaPlayback` foreground service with a Stop action. `ReaderActivity.onPause` starts it while reading and
  stops it otherwise; `stopTts` and `onDestroy` stop it too. The service owns no audio - the voice, the page
  follow and the sleep timer all stay in the reader's process, which is exactly why the process needs holding.
  Asserted on device by `SpeechServiceDeviceTest`: backgrounding the reader while it reads leaves the service
  running, and stopping the voice ends it.
- **Automatic backup.** [AutoBackup](Kairn/app/src/main/java/app/kairn/data/AutoBackup.kt) writes one zip per
  `autoBackupDays` into the SAF tree chosen in Settings, pruning its own `PREFIX` files to `autoBackupKeep`.
  Silent on failure by design. It was not exercised end to end at release time (a SAF tree cannot be granted
  from adb); it has been since - see "Test counts, and the two hops that were unproven".
- **Search cache.** [SearchIndex](Kairn/app/src/main/java/app/kairn/data/SearchIndex.kt) stores one gzipped dump
  per book under `filesDir/search/`, keyed by the book file's size and mtime. Two traps it hit: `DocumentFile`
  cannot stat a `file://` book (stat the copy directly), and `Link.href` is an `Href` wrapper while `Locator`
  wants a `Url`, whose `String` constructor is deprecated to ERROR level (use the `Url(String)` factory).
  Covered by `SearchIndexDeviceTest`.
- **Positions cache.** [PositionsCache](Kairn/app/src/main/java/app/kairn/data/PositionsCache.kt) stores the
  locator list `positions()` returns, one gzipped file per book under `filesDir/positions/`, valid against the
  same size+mtime stamp and a `FORMAT` constant that a pagination change bumps. Storing locators (rather than
  just counts) is what makes it worth it: the progress slider navigates with the restored `Locator` objects,
  via `Locator.toJSON()`/`Locator.fromJSON()`, which exist in 3.0.0. The reader's type size, margins and mode
  are deliberately not part of the key: positions come from the publication's content, so the same book gives
  212 either way, measured at 100% and at 242%. Written `.tmp`-then-rename so a kill
  mid-write cannot leave a half file. Settings' cache row counts search dumps and positions together, and
  "Clear cache" drops both. Covered by `PositionsCacheDeviceTest`: the JSON round-trip keeps hrefs, titles and
  progressions, a file that changed under the cache is rejected, rubbish reads as no cache, forget deletes,
  two saves of one book leave only the stored list behind, and prune takes departed books and any temp file a
  cancelled save left.
- **Daily sweep.** The MediaStore + storage walk now runs at most once every 24 h (`settings.lastSweep`);
  watched folders stay live and "Find books on this device" still forces it.
- **Rough edges.** Release assembly fails without a keystore unless `-PallowUnsigned`; dead link taps say why;
  the update sheet explains a refused install.

Re-released the same day (same versionCode 13, new APK) after a reader who restored a backup was left needing
a scan. Three changes: a missing book makes the sweep due immediately (`sweepIsDue`, unit tested), restore
clears the inherited `lastSweep` and scans at once, and picked files are copied into the app's folder like
"Open with" with `relinkOwnedCopies()` re-pointing records whose uri died. Read Mihon's `DownloadCache` for the
pattern: it re-derives file locations from the filesystem instead of trusting a stored uri, which is why an
update never asks its users to scan.

## 0.8.4 — 2026-10-30

Seven items from the audit, each with a test:

- `sweepIsDue` throttles a missing-book sweep to once an hour (7 unit cases) instead of walking storage on
  every launch.
- Settings survive a bad entry: `shelves`/`extraTags` skip JSON nulls (`getString` threw, which cost the whole
  file and is why a restored install came up in onboarding), and `Store.readSettings` keeps an unparseable file
  as `settings.json.bak` and drops keys one at a time instead of running on defaults (`SettingsResilienceDeviceTest`).
- `relinkOwnedCopies` takes a stat-only fast path for our own copies (`RelinkDeviceTest`).
- `SearchIndex.forget` via `Store.onRemove`, `prune(known)` for orphans (`SearchPruneDeviceTest`); cache stats
  measured on IO, not in composition.
- Auto-backup decisions extracted as `autoBackupIsDue`/`staleBackups` (6 unit cases). The SAF round trip stayed unproven then: a test `DocumentsProvider` is impossible ("Provider must be
  protected by MANAGE_DOCUMENTS"). It is proven by hand on a device now - see "Test counts, and the two hops
  that were unproven".
- `TtsFollowBehindLockTest` proves a page turns while the activity is STOPPED, with a resumed control: first run
  failed at progress 0.0 because the hook fired before page positions existed - a test bug, not a product one.
- `WifiTransferTest` retried once on a socket error (flaky under a loaded machine, not a server bug).

Tests: 86 JVM, 36 on device, lint 0 errors. The tap-zone test used a fixed 3 s sleep and raced the cold start
after the SDK bump; it now polls for the saved page turn.

## 0.9.6 — released 2026-11-09

Version 23, asset `Kairn-0.9.6.apk` 6,325,512 bytes, md5 `8a5d2301…`. A hardening release: fifteen defects found by attacking the app rather
than by using it, all closed, no feature added and no screen changed.

Position merge: `mergeBook` compared records by `lastRead` but `Backup.restore` wrote every `data/pos/` sidecar
over the live one unconditionally, so a merge rollback every book to the backup's page. `mergePositionJson`
applies the same rule to the sidecar (newer `lastRead` wins; `replace` still takes the archive).

Wi-Fi transfer: the accept loop serviced one connection at a time with a 20 s socket timeout, so one idle
socket (a browser preconnect will do) stalled every upload - measured 19 695 ms before, 307 ms after. One
worker per connection now, capped at 16, with live sockets closed by `stop()`. A request or header line over
8 KB is answered 400 instead of dropped. The four-digit code throttles after 20 wrong attempts
(`codeDelayMs`: 100 ms per further attempt, cap 2 s; only four-digit paths count, so `/favicon.ico` cannot
trip it), and an upload that would leave under 64 MB free is refused with 507.

Records and archives: a record id is a file name, and `"../../escaped"` wrote and deleted outside `files/data/`.
`Book.isSafeId` (`[A-Za-z0-9_-]{1,64}`) is enforced in `Book.from`, `Store.put` and `Store.remove`. An archive
now validates only when it holds `data/books/…` or `data/settings.json` and no entry containing `..`; previously
a traversal-only archive validated, restored nothing, and the replace branch pruned the library.

Reader: `minutesLeft*` returns null for `wpm <= 0` (0 divided by zero inside composition) and `readingWpm` is
clamped 60..1200 on read. `chapterTitles` walks iteratively with a 64-level cap - a 20 000-deep nav was a
`StackOverflowError`. `ReaderPrefs.from` clamps fontScale/lineHeight/paragraphSpacing/margins/warmth/brightness/
scrollSpeed/speechRate to the sliders' ranges. `Clippings.matches` needs 4+ characters for a containment match,
so "It" no longer claims Little Women, The Hobbit and White Teeth.

Elsewhere: `Update.semver` is bounded to whole 6-digit parts inside `runCatching`, `downloadFileName` keeps a
release tag from choosing a path, `Store.writeAtomic` never throws (a directory at the `.tmp` path failed a
whole restore), and the device sweep skips exactly `Android` rather than every name starting with it.

Verified: **195 JVM tests** (13 of them Robolectric compositions of the library, settings, add books and the
reader), lint 11 warnings all of them dependency-version notices, `assembleDebug` and `assembleRelease` build,
the APK carries no test framework, same CN=Kairn certificate as 0.9.5. Not verified: no book opened on a
device for this release; the reader's rendering path is unchanged.

## 0.9.5 — released 2026-11-04

Version 22, asset `Kairn-0.9.5.apk` 6,325,512 bytes, md5 `315e98bd…`. The two places in the bar are no longer
reserved: the **first two items of the arrangement** hold them, tools included. A tool there draws as a pill and
opens its sheet; a mode pushed past the second place waits behind More and still toggles, mint while running.
`BarItem.isMode` now only says whether an item is a live toggle, never where it sits, and `BarItem.MAIN_SLOTS` is
the 2. Settings' arrows step past any **visible** neighbour - hidden items still hold list positions, so stepping
into one would look like a dead arrow.

Auto scroll is filtered out when the page mode is not scroll, so the second place falls to the next arranged
item; a device test asserted the old assumption and had to switch scroll mode on to keep the two modes in the
bar. That test failing was the model working, not a defect.

Tab changes are 85 ms (fades 70/60) instead of 170, and the nav pill 80 instead of 160. Press feedback now also
covers nav tabs (0.93), chips (0.95), book covers in grid and shelf (0.96), the segmented control (0.97), the
colour swatches (0.93) and the reader's More row (0.97). Full-width Settings and sheet rows keep ripple only.

Verified: 138 JVM tests, **60 on device**, lint 0 errors, six locales at 394 keys, asset downloaded back and md5
matched, same CN=Kairn certificate.

## 0.9.4 — released 2026-11-04

Version 21, asset `Kairn-0.9.4.apk` 6,325,388 bytes, md5 `41a853c1…`. Motion, deliberately small: nothing runs
longer than 170 ms and no animation changes a layout, so a tap never waits on one.

Press feedback is one modifier, `pressFeedback` (kit/Motion.kt): 4% scale down over 90 ms and back, on `KButton`,
`KIconButton`, the reader's mode pills and its four tool buttons. The ripple stays.

Tabs slide a tenth of the width in the direction of travel over 170 ms with a 120/140 ms fade either side, and a
horizontal flick past 110 dp changes tab - the shell's `tabSwipe`. It yields to sideways scrollers, because a
child that consumes the drag cancels the detector: the Continue reading shelf is unaffected. The nav bar's
selection fades pill and tint over 160 ms.

Verified: 138 JVM tests; the 59-test device suite run twice back to back, green both times; lint 0 errors;
swiping checked by hand on the emulator in both directions, and vertical scrolling confirmed not to change tab.

## 0.9.3 — released 2026-11-04

Version 20, asset `Kairn-0.9.3.apk` 6,309,004 bytes, md5 `e02de92f…`. The Reader bar setting arranges as well
as hides: up/down arrows per row, swapping only with a neighbour of the same kind, and the bar draws modes and
tools in that order.

"More" became a slot in the arrangement instead of a fixed left-hand cell: it sits where the tools begin, so a
tool placed first puts More at the front with the mode pills after it. It stays the flexible piece, so the pills
fit on either side; with no tools the pills share the row, and a pill label is one line.

`AppSettings.barOrder` holds the arrangement. An item missing from a saved order is **appended, never dropped**,
so a bar item cannot vanish because an older file did not list it.

Translations were read back one language at a time against each file's own vocabulary. Four were correct as
written; the Vietnamese hint had English word order ("Những gì thanh ở cuối trang hiển thị") and is now
"Các mục hiển thị trên thanh ở cuối trang". "Move up" / "Move down" added in all five; 394 keys per locale.

Verified: 138 JVM tests, 59 on device, lint 0 errors, and the published asset downloaded back and matched.

## 0.9.1 and 0.9.2 — released 2026-11-04

Two hotfixes in one evening, both from the update sheet and the reader bar.

**0.9.1** (versionCode 18, asset `Kairn-0.9.1.apk` 6,306,092 bytes, md5 `571312a7…`). The update sheet drew the
release body - Markdown from the release page - in one `Text`, so readers saw `##`, `- ` and pipe tables:
`ui/UpdateNotes.kt` parses it into headings, bullets, tables and paragraphs now, and the body scrolls in a
bounded area instead of being cut at 500 characters. The sheet also shrank when a download began, because the
action row was content-sized; it is one slot with a 68dp floor, so its top edge does not move (a device test
holds that within 1dp).

**0.9.2** (versionCode 19, asset `Kairn-0.9.2.apk` 6,307,888 bytes, md5 `8d2c032c…`). **Settings → Reader bar**
switches off any of the six things the reader's bottom bar can show: read aloud, auto scroll, contents, search,
notes, display. Stored as `AppSettings.barHidden` - what is hidden, not what is shown - so a bar item added
later still appears for anyone who never opened the screen, and an unknown name is skipped rather than failing
the settings file. Hiding read aloud or auto scroll while it runs stops it.

Both carry the same CN=Kairn signature and install in place. Verified: 135 JVM tests, 57 on device, lint 0
errors, translations checked across all five locales (392 keys each), and each published asset downloaded back
and matched by md5.

## 0.9.0 — released 2026-11-04

Version 17, `versionName` 0.9.0, signed with CN=Kairn (cert SHA-256 `69086f40…`) so it installs over 0.8.6 in
place. Release at `/releases/tag/v0.9.0`, asset `Kairn-0.9.0.apk` 6,306,088 bytes, md5
`7b0013d56f7db680686c74942efdb3cf` (downloaded back after publishing and matched).

Nothing the reader sees changed: `app/src/main/res/` is untouched in the diff. This release carries the
internal rebuild from the SOLID audit (`SOLID_AUDIT.md`) - preference application, read-aloud, auto scroll, the
backup flow and the backup folder interface extracted, `ReaderActivity` 973 -> 822 lines, `AppShell` 299 -> 244,
tests 116/49 -> 124/52.

Verified on the emulator: 0.8.6 installed and onboarded, then `adb install -r` of the 0.9.0 APK succeeded with
no uninstall, and the app opened straight to the Library - the settings and library files survived the
upgrade.

The mirror's tag `v0.9.0` points at `Kairn 0.9.0` (`a2a1e26`); the development repo's tag points at the version
commit. Tree contents are identical at that point - compared per path, blob by blob.

## Distribution state (checked 2026-12-02)

GitHub Releases is the channel the updater points at: `pham-noah/kairn-reader`, one APK asset per release,
signed with the CN=Kairn key since 0.8.2 (0.8.0 and 0.8.1 were debug-signed, which is why updating those
needed an uninstall and a rescan). Latest: **v1.1.13**, published 2026-12-02, asset `Kairn-1.1.13.apk`,
6,492,299 bytes, sha256 `4e478620…`, signer `69086f40…` (1.1.12 was 6,473,347, 1.1.11 6,473,319, 1.1.1 6,473,479, 1.1.0 6,451,927,
1.0.5 6,404,119, 1.0.0 6,385,628, 0.9.6 6,325,512, 0.9.4 6,325,388, 0.9.3 6,309,004). `data/Update.kt` compares the tag against `versionName`
numerically, so 1.1.0 sorts above 0.9.6 - a string compare would put 0.10.0 first.

This section had drifted two releases behind: it still claimed v0.9.6 as latest while 1.0.0 and 1.0.5 were
published, because the checklist step that updates it ran after the publish and was skipped twice. The
release itself was unaffected - only the document a future release reads for its numbers.

**Two repositories, and they are not interchangeable.**

- `pham-noah/kairn` is the development repo. It needs credentials even to read, and the release keystore
  lives beside it in `../../Kairn-keys/`.
- `pham-noah/kairn-reader` is the public mirror - what the updater and F-Droid point at, and where the store
  screenshot URLs resolve. Its history is a replay: 99 commits against the development repo's 177, the
  shared work under the same messages, and the tip commit renamed to `Kairn <version>`. **The two histories
  share no SHAs**, so no merge or fast-forward can check the mirror; the trees are compared directly instead.

Asset naming has drifted: `Kairn-release.apk` (0.8.0-0.8.3), `Kairn-release-084.apk` (0.8.4), then
`Kairn-<version>.apk` (0.8.5, 0.8.6). The updater picks its asset by pattern rather than by this convention,
so an old name still updates - it is the person reading the release page who is misled. `RELEASING.md` now
fixes the name going forward.

Tags: the mirror has carried `v0.1.0`-`v0.8.6`, one per release. The development repo carried only `v0.1.0`
and `v0.8.5` until 2026-11-04, when `v0.8.6` was cut on `a9401c2` and pushed; `v0.2.0`-`v0.8.4` still exist
only in the mirror.

The keystore moved and its properties file did not: `Kairn-keys/keystore.properties` pointed `storeFile` at
`C:\Users\Noah\Documents\Kairn-keys\kairn-release.jks`, which no longer exists - the key now sits in
`F:\App Projects\Kairn-related\Kairn-keys\`. The path is fixed as of 2026-11-04. A stale `storeFile` is
not a build error until the release build reaches signing, after the whole compile has already run. Verified after the fix: a release build on 2026-11-04 signs as CN=Kairn, certificate SHA-256
`69086f40...`, the same digest 0.8.2 introduced.

F-Droid: merge request **!52993** ("New app: Kairn (app.kairn)") was **closed by a maintainer on
2026-10-19**, and it was submitted against **v0.3.0** - the repo has since published eleven releases,
v0.6.0 through v0.8.6. Two consequences:

- **The store metadata is written and current.** `fastlane/metadata/android/en-US/` holds the title, a
  69-character short description, the full description and changelogs up to `16.txt`, plus phone
  screenshots. What is missing is only the recipe, which lives in `fdroid/app.kairn.yml` as a draft.
- **The store build must ship with `self_update=false`.** `res/values/bools.xml` carries the gate; the
  recipe sets it for the F-Droid build, or the store build offers in-app updates, which F-Droid forbids.

The draft recipe pins **0.8.5 / versionCode 15** and is therefore one release behind: versionCode, version
and commit get bumped together before resubmitting. Overriding the flag still happens by editing source in a
`prebuild` sed, which is cruder than a gradle property - that change is Noah's call.

Do not rediscover this as news: the F-Droid submission is closed and stale, not pending.

## 1.0.0 — released 2026-11-12

Version 24, asset `Kairn-1.0.0.apk` 6,385,628 bytes, md5 `40f844d6cf387e848a1006eb43ff1f0d`, sha256
`6aa45337…`, signed with CN=Kairn (SHA-256 `69086f40…`) so it installs over 0.9.6 in place. Tagged `v1.0.0`
in both repositories; the mirror's `v1.0.0` points at `8b0e681` ("Kairn 1.0.0"), which is the replayed tree.
The asset was downloaded back after publishing and matched by md5.

F-Droid is deferred to next year by the owner's decision; `fdroid/app.kairn.yml` in this repo is a draft at
1.0.0 with its commit left as a placeholder, so the next attempt starts from the current build rather than
0.8.5.

## The four things that make it a 1.0

Version 24. Four features, not a feature dump: the differentiator the app already claimed, and the three
holes a real library hits.

### Read aloud: character voices

`ui/SpeechCast.kt` decides, from the chapter text alone, who is speaking: quoted spans, an attribution verb,
and the capitalised name nearest it - but only outside the quotes, because the first word of a spoken line is
capitalised too. The rule that outranks the heuristic is in the code comment: **a wrong voice is worse than a
flat one**, so a line it cannot attribute is read by the narrator. Two known voices and an unattributed line
alternate, which is the one inference the text itself supports; three or more do not. The cast is capped at
six.

`ReaderLogic.ttsPieces(text, spans)` now breaks an utterance on a change of speaker, never inside one, and
`ReaderTts` applies a voice and a pitch between utterances only (a `setVoice` per sentence is a round trip to
the engine). The engine is asked for two distinct voices in the system language; slots 1-4 are those two at
different pitches, because a phone has far fewer voices than a book has characters. The cast is one small
file per book (`data/cast/<id>.json`), with a per-book switch, and it is in the backup.

**The unmeasured part, and it is the one that matters:** switching voices between queued utterances is not
uniformly supported. Some engines re-initialise and leave an audible gap. `KairnPerf: tts gap Nms before i`
was added for exactly this and **was not measured, because no device was attached during this release**.
Until someone reads a chapter with the cast on, "character voices" is a code path with tests, not a promise.

### Series

`data/EpubMeta.kt` reads the OPF directly - `calibre:series`/`calibre:series_index`, or EPUB 3's
`belongs-to-collection` when its `collection-type` is `series` - along with description, publisher, date and
language. Readium's `Metadata` does not expose any of those. Two stream passes over a few-kB entry at import;
records imported before 1.0 are filled in by a bounded background pass (`Library.backfillMeta`, 40 per launch)
and marked `metaRead` so an OPF that held nothing is not re-read forever. The DOM is hardened the same way the
OPDS parse is: doctype and external entities refused.

Series sort keeps a series together in its own order and puts everything else after it by title.

### About this book

`ui/screens/BookDetailSheet.kt`: the one place a book's own facts and its actions live together. The body is
extracted from the sheet as `BookDetailContent` so a JVM composition can assert it - a ModalBottomSheet is a
Dialog window and does not draw under Robolectric.

### OPDS

`data/Opds.kt` parses Atom (Calibre's content server and everything else), resolves relative hrefs, prefers
an explicit thumbnail link, and refuses a doctype/entity. `data/OpdsClient.kt` is the second thing in the app
that opens a socket: 15/20 s timeouts, an 8 MB feed cap, a 1 GB book cap, a partial download deleted rather
than left to be imported, and only `http`/`https`. `ui/screens/CatalogScreen.kt` is list → browse → download →
import; nothing is fetched until a row is tapped and covers are not fetched at all.

Two consequences worth knowing:

- **Cleartext is now permitted** (`android:usesCleartextTraffic="true"`). A Calibre server on a LAN serves
  http, and the address is typed by the reader; the app still only ever talks to what it was pointed at.
- **A catalog password never enters a backup.** `Backup.write` writes `AppSettings.withoutSecrets()` into the
  zip, so a restore brings the catalogs back with empty passwords. The settings file on the device keeps them.

### The adversarial pass, before anyone saw it

Nine defects in the four new surfaces, all fixed, all with a probe that now guards them
(`kairn-qa/BREAK-REPORT-2026-11-12.md` carries the full report and the list of what held up):

- a removed book kept its `cast/<id>.json` (`Store.remove`); mutation-checked probe;
- a catalog page whose "next" pointed at itself grew the list forever (`Opds.appendPage`: dedupe, 500 cap,
  `next` cleared at the cap);
- no bound on any text taken from a feed, an OPF or a restored record (title 300, author 200, series 200,
  description 4000, and so on at the parse boundary);
- a failed download left its partial file (`return null` did not delete; only exceptions did);
- a catalog download had no free-space floor, while the upload path has refused under 64 MB since 0.9.6;
- `Backup.write` built entry names with `File.path`, so only an Android-made zip matched the `data/books/`
  restore rule - now always forward slashes;
- 2 000 quotes in a chapter queued 4 000 utterances (`SpeechCast.MAX_SPANS = 1000` reads such a chapter in one
  voice, deliberately);
- `FRODO` and `Frodo` were two characters (canonicalised to the first spelling);
- the add-a-catalog form said "Username (optional)" twice per field.

Held up under attack: a 10 000-entry feed (623 ms), a 40 MB zip bomb, doctype/entity refusal in both parsers,
`file:`/`javascript:`/control-character hrefs, megabyte restored records, a 1 000-voice cast file, hostile
catalog entries that are dropped one at a time, and the backup's password stripping (proved by reading the zip).

### What was verified for 1.0.0

**JVM tests only.** No phone and no emulator were available (the only AVD cannot boot on this machine), so:

| | state |
|---|---|
| attribution (11 cases: names, pronouns, articles, curly quotes, alternation, cap, span coverage) | green |
| piece splitting by speaker, offsets preserved | green |
| cast file round-trip, hostile id, broken file, slot clamps | green |
| OPF parse (Calibre, EPUB 3, description cleanup, doctype, garbage) | green |
| OPDS parse (Calibre page, absolute and relative hrefs, next page, empty feed, doctype, non-http href) | green |
| book detail sheet drawn on the JVM (7 cases) | green |
| **247 JVM tests, 0 failures; lint 0 errors / 12 warnings (dependency versions)** | green |
| the nine hardening probes above (data layer, cast, backup secrets, catalog screen composition) | green |
| `check_translations.py` | 429 keys, six locales |
| the cast actually sounding like different people | **not measured** |
| the catalog download against a real Calibre server | **not measured** |

## 1.0.5 — prepared 2026-11-16

Version 25. A fix release: no new feature, four pieces of chrome that assumed the reading bars never move, and a
test suite that had not compiled from clean since 1.0.0.

The reader's toast pill (the one that says "Bookmark added") cleared the bottom bar with a fixed 200dp offset, so
it hung mid-page whenever the bars were hidden — 567dp down a 780dp page — and it could not be dismissed: the
Activity's swipe gate only excluded the bottom bar, so a flick that started on the pill armed the page turn and
then swallowed the `ACTION_UP` before Compose saw it. The chapter moved under a message that stayed. The pill now
follows `ui.bars` (bar height while drawn, navigation inset when hidden), carries swipe-to-dismiss that consumes
its own drag, and reports its band so `ReaderActivity` can tell a swipe meant for it from a page turn. The top bar
publishes its bottom edge for the same reason — a drag on the back arrow or the bookmark button used to change the
chapter. `ReaderLogic.flickPagesFrom` is that rule as a pure function, tested in `FlickZoneTest`. The footnote card
and the jump-back pill follow the same chrome offset, and both transient pills now share one bottom stack (action
above message) instead of the jump-back pill floating under the top bar.

The build side: `ReaderActions` gained `setCastEnabled`/`setCastVoice` at 1.0.0 and two fakes were never updated,
so `:app:compileDebugUnitTestKotlin` and `:app:compileDebugAndroidTestKotlin` were red from a fresh checkout while
an incremental build here kept reporting green. Both fixed; `ReaderScreenUiTest` (7) and `ScreensUiTest` (3) run
for the first time. New coverage draws what no test had: `ToastPillUiTest` (12), `WholeAppUiTest` (15, every sheet
body plus onboarding, collections and backup, with hostile data) and `FlickZoneTest` (6). `StatsSheet` and
`UpdateSheet` now delegate to `StatsContent`/`UpdateContent` for the same reason `BookDetailSheet` already did.

**Verified:** 294 JVM tests, 0 failures; lint 0 errors / 8 warnings / 0 hints; `assembleDebug` builds; both test
source sets and the instrumentation suite compile with `--rerun-tasks`; translations 429 keys in six locales. CI on
the public mirror is green (`327f346`), with the four GitHub actions off the deprecated Node 20 line.

The eight remaining lint warnings are one wall, not eight chores: the 2026 androidx tier and Readium 3.4.0 both
require AGP 9.1.0+, and Readium 3.4.0 wants compileSdk 37 plus Kotlin 2.4 metadata. The chain was walked to
`IrGenerationExtensionException` and reverted; the migration is its own task with a device pass, because
Compose 1.7 → 1.9 is a runtime change.

**Not measured:** no device was attached for this release either, so the pill's new position and its swipe are
geometry measured on a 360×780dp test screen, not felt by a hand. The cast still has its 1.0.0 gate: one chapter
read aloud with `KairnPerf: tts gap` behind it.

**Distribution:** asset `Kairn-1.0.5.apk`, 6,404,119 bytes, md5 `5b3e24194c0420013119c1b3f4765f88`, sha256
`a4b25e17…`, signed with CN=Kairn (SHA-256 `69086f40…`) — the same certificate as 1.0.0, so it installs over it in
place. Tagged `v1.0.5` in both repositories. The asset was downloaded back after publishing and matched by md5.

F-Droid remains deferred; `fdroid/app.kairn.yml` carries 1.0.5 / versionCode 25 with its commit still a
placeholder, as at 1.0.0.

## 1.1.0 — in development (prepared 2026-11-24)

Not released and not bumped: `versionCode` is still 25 and `versionName` still `1.0.5`. The changelog
(`changelogs/26.txt`) and the release notes (`kairn-release-notes-1.1.0.md`) are written so the release is one
edit from starting; the edit is not made until it is asked for.

Everything since `v1.0.5`, on top of it. The feature set: a reading goal with a streak, a night schedule that
follows the clock, series editing and sorting, large type held up through every sheet, the first five sheets
ever drawn, a tablet pass, and the shelf and backup fixes - including a grid-and-sort setting that a round trip
through backup used to drop, caught by the round trip rather than by a screen.

The last three, all defects with a seam a reader could point at:

- **The cast asked a reader to choose four numbers.** `TtsSheet` drew four chips labelled Voice 1-4 per
  speaker; nothing said what a slot sounded like, so the only way to find out was to hand a character a voice,
  wait for it to speak and live with it. `ReaderTts.preview(slot, text)` speaks one line in one slot on the one
  engine (a flush, not a second synthesizer), remembers the chapter as `(piece, offset)` and re-queues it when
  the sample ends; the sample carries a non-numeric utterance id, which the progress listener already ignores,
  so the page never jumps. The sheet now opens with four pads, each naming its slot ("Narrator, lower" ...
  "Second, higher") and playing the same sentence, which is what makes them comparable. `VoiceLegend` /
  `VoicePad` in `ReaderSheets.kt`, covered by `SheetAuditionTest`.
- **The notification was a title and a Stop button.** No `MediaSession`, so no lock screen, no headset button,
  no car, no chapter skip, and the two lines never said which book or which chapter. `SpeechService` now owns a
  framework `MediaSession` (minSdk 26, nothing here needs the support shim), posts a media-style notification
  with book, chapter and four actions, and `ReaderSpeech.publishState()` keeps it in step from every path that
  changes speech or chapter. Pausing keeps the service running - a notification that vanishes on pause cannot
  offer a Resume. `SpeechNotificationTest` draws it on the JVM.
- **The page was per book and there was no way to say "all of them".** `Store.applyPrefsToAll` writes the
  current settings to every record through the same coalescing queue as a single change, and `DisplaySheet`
  ends with "Apply to every book" under the reset. `StoreTest` covers memory, disk and the no-op case.

**Verified:** 342 JVM tests, 0 failures, 31 skipped (311 ran); `assembleDebug` builds; translations 455 keys in
parity across six locales. New coverage: `SheetAuditionTest` (3), `SpeechNotificationTest` (5), `StoreTest` +2.
Both sheet footers and the four pads are in the QA shots (`sheet-tts`, `sheet-display`), which needed the sheet
cap lifted to `maxHeight` to be drawn whole.

**Not measured:** no device pass yet - the pads' tap targets, the sample's gap before the chapter resumes, and
the notification on a real lock screen, a headset and a car are geometry and Robolectric until a phone is
attached. The 1.0.0 gate still stands: one chapter read aloud with `KairnPerf: tts gap` behind it.

**Still open:** the AGP 9.1 / Readium 3.4 migration (the eight lint warnings), unchanged and still its own task.

## 1.1.1 - released 2026-11-24

Version 27, asset `Kairn-1.1.1.apk`, 6,473,479 bytes, md5 `f980ce2ce21dd76b735c10f2294f08a7`, sha256
`5648bb3f792e9ffb…`, signer `69086f40…` - the same certificate as every release since 0.8.2, so it installs
over 1.1.0 in place. Tagged `v1.1.1` in both repositories.

The follow-up to 1.1.0's UI pass: four things off the pre-release list, each of them about the app knowing
something before the reader has to tell it.

- **Positions at import.** `Library.addBook` measures a book after `store.put` on a scope with
  `limitedParallelism(1)`, so a folder sweep of two hundred books does not become two hundred zip walks.
  `ImportPositionsTest` drives the real `addBook` over a real two-chapter EPUB: the cache is empty before and
  13.058s later parses back into positions. This is the first end-to-end proof that the warm actually lands.
- **Reading presets** (Compact / Comfortable / Large print) move four numbers in one tap and draw the page
  they produce. Measured off `reading-defaults.png`: 6, 5 and 4 rules at 5, 6 and 7 px. `ReadingPreset.of()`
  runs backwards, so nudging any slider deselects the tile instead of lying about it.
- **Bar presets** (Minimal / Standard / Voice). The first render drew three identical two-pill glyphs - the
  captions were doing all the work - so each slot now carries its tool's mark.
- **Accent from the cover.** `CoverAccent` keeps the cover's hue, pins saturation and lightness into the band
  the five hand-picked accents occupy and derives the ink by the same rule. Measured on the render: pill fill
  `(153,144,95)`, ink contrast 4.95:1. Sixth swatch is a colour wheel; the shelf uses the last-read book, the
  reader its own.
- **A 2.0x defect the shots caught.** Three captions across a phone ellipsised to "Large p...", so both preset
  rows become full-width tiles above 1.5x type.

**Verified:** 358 JVM tests on debug (320 ran, 38 skipped, 0 failures) and 250 on release (0 skipped, 0
failures); `lintDebug` clean; `assembleRelease` 19m14s from a deleted `outputs/apk/release/`; translations 464
keys in parity across six locales. The artifact carries its own proof: `aapt2 dump badging` reads
`versionCode='27' versionName='1.1.1'`, the resource table holds seven `s_preset_*` entries, and the R8 mapping
lists `CoverAccent`, `ReadingPreset` and `BarPreset` - the class names are obfuscated in the dex, which is why
a dex-literal grep finds nothing on a minified release.

**Not measured:** no device pass. The baseline profile still has no `adb` to generate it on, the WebView
warm-up still has no stopwatch, `CoverAccent`'s single thumbnail decode on the composition thread is a
reasoned-small cost rather than a timed one, and the presets' real-phone feel is geometry and Robolectric
until a phone is attached.

## 1.1.11 - released 2026-11-24

Version 28, asset `Kairn-1.1.11.apk`, 6,473,319 bytes, md5 `2c87a3d466ce04fd5261eb27da7594d8`, sha256
`63ee1d264e8d497e…`, signer `69086f40…` - the same certificate as 1.1.1, so it installs over it in place.
Tagged `v1.1.11` in both repositories. The number is 1.1.11 because it was asked for by name; nothing shipped
between 1.1.1 and 1.1.10, and `data/Update.kt` compares tags part by part as numbers, so 1.1.11 reads above
1.1.1 either way.

Four defects off a phone running 1.1.1, three of them things six review rounds of screenshots had passed.

- **The black mark beside the chips** was `ui/kit/ScrollFade.kt`: a 28dp band painted in `K.bg` over a row whose
  backdrop is a wash of `K.bg`. Measured `(5,16,20)` against `(31,48,56)`. The file is deleted and the collections
  row is a plain `LazyRow` whose last chip the screen edge cuts. A DstIn mask over an offscreen layer was written
  first and taken back out: Robolectric's renderer ignores the blend, so no shot could tell the mask from the band,
  and anything a shot cannot show will be wrong on a phone. The shot harness painted flat `K.bg`, which is exactly
  the one backdrop where a `K.bg` band is invisible - that is why the defect survived the review rounds.
- **Three chips on one line.** The natural pills were 390dp on a 411dp phone and Finished wrapped; equal thirds
  ellipsised to "Readi... 1" at 360dp. The row now measures its own labels with `rememberTextMeasurer` in the
  styles it draws them, keeps the counts when they fit, drops them when they do not, and goes to a wrapping
  `FlowRow` above 1.5x type. `LibraryScreenUiTest.the_three_status_chips_share_one_row` asserts equal label tops.
- **Haptics.** `View.performHapticFeedback` is a request the system may drop; `Haptics` now drives
  `Vibrator`/`VibratorManager` directly - `tick` 12ms @47%, `toggle` 20ms @74%, `longPress` 32ms @255 - with
  `VIBRATE` declared and `USAGE_TOUCH`. The filter chips had none at all; they tick now.
- **The seek bar.** Two faults in one gesture: the bar folded away four seconds after the last *tap* while a
  thumb was on the slider (a drag counted as no touch, so the gesture was cancelled mid-seek), and a release
  snapped the knob back to `bookProgress`, which is only written when the next locator lands. A `seeking` flag
  suspends the fold and clears on any hide; `ReaderLogic.seekValue`/`seekHeld` hold the released value until
  progress moves off it, with a 1.5s timeout.

**Verified:** 372 JVM tests on debug (331 ran, 41 skipped, 0 failures) and 257 on release (0 skipped, 0 failures);
`lintDebug` clean; `test lintDebug assembleRelease` 6m24s from a deleted `outputs/apk/release/`. The artifact
carries its own proof: `aapt2 dump badging` reads `versionCode='28' versionName='1.1.11'` and lists
`android.permission.VIBRATE`, which **1.1.1's badging does not contain** (count 0) - the one change in this
release that is visible from outside the dex; the R8 mapping lists `app.kairn.ui.kit.Haptics` and no longer
contains `ScrollFade`.

**Not measured:** no device pass - the drag fix is proven against the real composable with the Compose clock
stopped (`the_bar_does_not_fold_away_under_a_thumb_on_the_seek_bar` holds a thumb for 4.6s and asserts the bar
stayed; `a_released_seek_does_not_snap_back_before_the_reader_lands` asserts the knob stays above 0.6 while
`bookProgress` is still 0.42), and haptics are `ShadowVibrator`, not a motor. No `adb` on this machine.

## 1.1.13 - released 2026-12-02

Version 30, asset `Kairn-1.1.13.apk`, 6,492,299 bytes, md5 `035a483dc0903c45ec6eb9e4e7db4ce5`, sha256
`4e4786209e9a8ccd…`, signer `69086f40…` - the same certificate as 1.1.1 through 1.1.12, so it installs over
1.1.12 in place. Tagged `v1.1.13` in both repositories.

An ambient system, one theme row, a display sheet that holds at 2x, and a dead-code pass.

- **Ten washes.** The seven presets were drawn as hue dots, which cannot separate Sunset from Ember: six degrees
  apart, and a dot of the lead colour flattened every choice to one brightness. A dot now draws the wash it
  stands for - where the light falls, not what colour it is - and the three that are not a colour take a mark
  (Custom the wheel as a thin ring, Match the accent row's five-colour sweep, Plain the bare base). Intensity is
  one float, 35%..160%, defaulting to exactly 1.0 so an existing setting does not move; Custom is a 0..359 hue
  rail persisted as an Int; Match reads the last book's cover hue through the same read `Accent.MATCH` uses and
  falls back to the stored hue with no cover. Both new enum names are appended and both new values are optional
  reads with coercion, so a settings file written by 1.1.12 still parses. `AmbientWashTest` covers the custom
  and matched recipes.
- **One theme row.** Settings, the Display sheet and onboarding each drew the five page tones, and only
  Settings handled type growth. All three call one row now: names under the dots while they fit, the chosen name
  printed once beneath past 1.5x.
- **The Display sheet at 2x.** Values drop under their labels ("onlySyste"); paper and ink names sit above their
  dots (the 42dp gutter split "Paper" into "Pa" and "per"); a segmented control with more than three options
  becomes a column of full-width rows (five font names truncated to "Def... Lite... Ma..."); and the
  custom-colours hint moves under its title. Two- and three-way segments are untouched on purpose.
- **Dead code.** Seven declarations and forty imports, found by counting every declaration against every
  reference rather than by reading: `AutoBackup.DAY_MS`, `Library.SWEEP_EVERY_MS`, `SpeechCast.WINDOW`,
  `Library.destUri`, `Stats.markFinished`, `OpenPrefetch.discardAll`, and `ReaderTts.slotForTest`/`speakerCount`.
  No behaviour change, and no orphaned strings, drawables, fonts or raw resources.
- **Device paths covered.** `.maestro/` carries four flows (onboarding, search, settings, reader) and
  `tools/maestro.sh` boots a headless AVD, installs the debug APK and runs them; 4/4 in 1m52s on a warm
  emulator. The instrumented sources still compile in the gate.

**Verified:** 401 JVM tests on debug (354 ran, 47 skipped, 0 failures) and 277 on release (0 skipped, 0
failures); `lintDebug` 0 errors (24 warnings, 1 hint); `test lintDebug assembleRelease` 5m57s from a deleted
`outputs/apk/release/`. `aapt2 dump badging` on the artifact reads `versionCode='30' versionName='1.1.13'` with
all four ABIs, and `apksigner` reads `CN=Kairn` with digest `69086f40…`, equal to 1.1.12's. The APK is 19 KB
larger than 1.1.12 (`classes.dex` +21,272, `resources.arsc` +2,568 for the new strings in six locales): the
ambient code is larger than the seven declarations it displaced.

**Not measured:** no device pass on the new screens - 2x legibility is proven by the shot set
(`onboarding-huge`, `sheet-display-huge`) and the Maestro flows, not by a person reading on a phone, and the
shot harness renders on its own flat backdrop, which is exactly the blind spot that hid 1.1.11's `ScrollFade`
band. A reading pass on a device is the first thing to do before 1.1.14.

## 1.1.14 - released 2026-12-03

**What this release is.** The glass became something you can see, and one real reader defect got fixed.

- **Sheets are a lens.** `ui/kit/Lens.kt` bends the screen behind a sheet with an AGSL `RuntimeShader` on API 33
  and up, for every sheet in the library tab and the shell's own two. Three rules cost a device pass each: the
  uniforms are read when the effect is *constructed*, so it is rebuilt inside `graphicsLayer` every frame; the
  shader samples only its own layer, so the host paints the same wash inside it; and the tab bar stands down
  while a sheet covers the window. Dispersion stays in the outer band (`smoothstep(0.80, 1.0, bevel)`, 2px, mix
  0.45). Android 12 gets a Haze 1.5.4 backdrop blur; below API 33 the old dialog sheet runs unchanged.
- **Flow replaced Still/Liquid.** `AppSettings.glassFlow` is a 0..1 float, read with the old boolean as its
  fallback (`optDouble("glassFlow") ?: liquidGlass`), so a saved choice survives; the old two words are the
  rail's end captions. At 0 the lens still bends and stands still, and reduced motion outranks the slider.
- **One material.** `Overlays.kt` owns the single `SheetGrabber` and the `SHEET_SCRIM_LENS/SOLID/PLAIN` values,
  so the AGSL host and the Material sheet no longer disagree about handle and dimness; `KSubHeader` wears the
  same plate the bar does; the nav pill and the selected tab sit on one glass recipe; `KSlider`'s rail is a lit
  capsule with a hairline.
- **Four sheet defects, found by opening every sheet on a phone.** A pane taller than the screen drew its
  grabber and title under the status bar and left the last fields past the bottom edge - capped at
  `screenHeightDp - statusBars.getTop - 28.dp` with only the body scrolling. A sheet that closed itself from its
  own button never reset the lens and left the app as a permanent full-screen blur - the effect is gated on the
  content being non-null and progress snaps to 0. Two detail buttons share the row evenly instead of breaking a
  label over three lines. A backup filename ellipsises instead of breaking mid-word.
- **Read aloud no longer ANRs.** Tapping it logged *Input dispatching timed out, waited 5004ms* and *tts first
  audio 83350ms (init took 2855ms)*: `TextToSpeech`'s constructor binds the engine on the calling thread, and
  `ReaderLogic.ttsPieces` walks the whole chapter. Both now run on a `HandlerThread` the engine owns, with every
  listener callback hopping back to `main` before it touches state and a `generation` token dropping a split that
  a `stop()`, a preview or a newer `speak()` overtook. `pendingInit` parks an init status that arrives before the
  engine hop; `shutdown()` quits the thread.

**Verified:** 412 JVM tests on debug (364 ran, 48 skipped - all `Shots`), 0 failures; `lintDebug` 0 errors, 30
warnings, 1 hint; `:app:assembleDebugAndroidTest` compiled, which is the check an interface change needs;
`testDebugUnitTest assembleDebugAndroidTest lintDebug assembleRelease` 4m46s from a deleted
`outputs/apk/release/`. `aapt2 dump badging` reads `versionCode='31' versionName='1.1.14'`; `apksigner` reads
`CN=Kairn` with digest `69086f40…`, equal to 1.1.13's, so it installs over it. The APK is 6,551,096 bytes, 58,797
larger than 1.1.13 (the lens, the Flow preview and the TTS threading).

**Device evidence:** emulator-5554 (540x1200, 240dpi), Glass theme. Every sheet opened and screenshotted: book
detail, actions, edit details, add to a collection, new collection, Collections, Reading defaults, Stats,
Language, licences, Backup and restore, reader contents. Read aloud on a normal chapter: engine bound off the
main thread, `tts pieces 2 in 19ms`, first audio 233ms, highlight following past 23% of the chapter, no ANR, and
the engine thread gone after leaving the reader.

**Not measured:** no physical phone. Sub-500ms motion, real TTS latency and audio output are unobserved; the
pause button could not be driven from the shell because the reader's bars fold about four seconds after a touch.
On a synthetic 2.8M-character chapter the split still takes a long time - off the UI thread now, so it waits
rather than freezes, but it is not fast. `Restore from a file`'s picker never rendered in three attempts and is still unverified.

## 1.2.1 — released 2026-12-09

**What this release is.** The ten commits that 1.2.0 stopped short of. 1.2.0 was cut on 2026-12-08 from the
working tree as it stood that morning; ten commits landed in the private repo afterwards (`5685de8`..
`d125dec`) and never reached the mirror, so the app in the store download is missing the status track, the
Solid palette, the Motion table, the header pass, the search-sheet crash fix and two locales' wording. A
published asset is not replaced, so those ten commits ship here as 1.2.1 / versionCode 33. The full story is
`kairn-release-notes-1.2.1.md`; the user-facing lines are
`fastlane/metadata/android/en-US/changelogs/33.txt`, and `changelogs/32.txt` was corrected to describe what
1.2.0's APK actually contains rather than what the tree did.

- **The status filter is one track**: Want / Reading / Finished as three equal segmented cells with counts,
  replacing three chips that measured their own words and wrapped at 1.5x on a 360dp phone. The chosen cell
  now uses the same near-white pill and dark ink as the shelf chip above it, in Glass and in Solid, and the
  glass track gained the hairline its well never had over a sheet's panel.
- **`object Motion`** states the six specs the app needs (damping ratio and response, converted once) and
  everything interactive reads from it. Three screens stopped spending the accent on things that do not act.
- **Solid has its own material** (#1C1C1E card, #3A3A3C hairline, wash at 45%) instead of reusing the glass
  palette; the library header's four 44dp circles are glyphs in 48dp boxes and Add moved to the toolbar; the
  empty library stops drawing its mark twice and Collections stops ringing its Add in a disc.
- **The backup nudge is a row**, not a card: glyph, sentence, text link, dismiss. A 46dp cover keeps its
  colour and drops the 7sp generated title.
- **The search sheet's duplicate layout key crash is fixed**, its results take precedence over the
  three-letter note, and its chapter label prints once per chapter.
- **Rows under large type**: the nudge's CTA drops to its own line in words instead of becoming a bare glyph,
  and grid titles reserve two lines so authors line up.
- **Finnish and Japanese** stop naming a half-read book with the same word as the Finished filter — `luettu`
  and `読了` become a bare `42 %` and `読了率42%`.
- **Landscape and Japanese-at-1.5x were photographed for the first time** (891x411, and a 360dp phone), and
  `tools/reader-page.py` draws the reader's page as HTML so its measure is countable: 51 characters a line at
  411dp, all three presets inside the 32-52 band.

**Engineering change in the same span.** `SearchIndex.searchIn`'s substring scan is `SearchScan.scan` now -
pure, no Context, disk or Readium - and `Kairn/epubbench` is a host-JVM module (not shipped) whose
`syncShipped` task copies `Words.kt`, `EpubMeta.kt` and `SearchScan.kt` in byte-identical, so a profiler
measures the app's own code. No port was adopted on a speed claim: `Words.count` measured a tie against
Rust (24.8-27.0 µs against 26.1-26.7 over 539 chapter arrays). `.fast/` (169 MB of recordings) is gitignored.

The reader's tap bands are `ReaderLogic.tapAction` now. They were written out twice in the Readium tap
listener - a scroll-mode branch and a paging branch, the RTL mirror spelled out in both - and nothing tested
either copy: `ReaderTapZoneTest` proves two of the four paths on a device and nothing proved the boundaries,
the middle, or "a chapter too short to scroll keeps its edges". Seven JVM tests pin the rule now
(`ReaderTapZoneLogicTest`), including the degenerate zero-width layout, and the listener is a `when` over its
answer. No behaviour changed: same bands, same RTL mirror, same scroll-mode exception.

The volume rocker's gate is `ReaderLogic.volumeTurn` for the same reason: the three-part condition lived in
`onKeyDown`, the release swallowed the keys again by a copy of it, and neither had a test - so "a page turn
must not fire while the search field or the note editor has the keyboard" was checked by typing on a phone.
Five JVM tests (`ReaderVolumeKeyTest`) pin it, both handlers read the same answer, and the release still
swallows exactly the presses the press took. No behaviour changed.

**Verified on this tree, 2026-12-09:** `tools/gate.sh full` — BUILD SUCCESSFUL in 2m 27s, **434 tests,
0 failures** (377 ran, 57 skipped — all `Shots`), `lintDebug` **0 errors, 30 warnings, 1 hint**, and
`:app:assembleDebugAndroidTest` compiled, which is the check an interface change needs.
`:epubbench:compileKotlin` green on its own.

**Distribution.** `:app:assembleRelease` (3m 50s) produced `app-release.apk`, 6,552,016 bytes, sha256
`d426b1d944bfd206bc6d9ba64b0979d8d4f83eb40ca79d6f2aa1015f2b6f3fb4`, signed with the same key as every
release since 1.1.8 — certificate SHA-256 `69086f40825469ad5b504878e27571d063af33e3ee79d15a42c25735cfb49f8c`,
`CN=Kairn`, checked with `apksigner verify --print-certs` against the published 1.2.0 asset. Badging reads
`app.kairn 33 / 1.2.1`, minSdk 26, targetSdk 36, four ABIs. Published as `Kairn-1.2.1.apk` on
`pham-noah/kairn-reader` from tag `v1.2.1`, whose tree is the mirror of the private commit tagged `v1.2.1`.

**On a device, same day:** the tap bands were exercised on a fresh Android 15 AVD (`kairn-35`, x86_64
google_apis), not on a phone: `app.kairn.ui.ReaderTapZoneTest` 2/2 - a right-edge tap pages forward in a
left-to-right book and a left-edge tap pages forward in a right-to-left one, asserted on the saved position -
plus `ReaderBackDeviceTest`, `TtsFollowBehindLockTest` and `SpeechServiceDeviceTest`, each BUILD SUCCESSFUL.
That covers the gesture surface and the read-aloud handoff on a real Android runtime. It does not cover feel:
haptics, motion and the lens are unobserved, and an emulator is not the device the shelf is judged on.

**Prepared, not released.** `versionName`/`versionCode` (1.2.0 / 32) were committed in `628a5d0`. There is
no tag, no signed APK, and `fdroid/app.kairn.yml`'s `commit:` is a placeholder until the mirror tag is cut.
The asset's byte count, md5 and signer digest are pending the signed build and are deliberately absent here
rather than guessed. No device pass has been run on 1.2.0: every number above is JVM or lint, and motion,
haptics and the lens's feel are unobserved on a phone.


## 1.3.0 — released 2026-12-18

Version 34. The resume card, and finishing a book properly: the loop the library opens now closes at the
end, and the reading record counts what it claims to count.

- **The one open loop.** The most recent unfinished book gets a full-width card at the top of the library:
  cover, title, the exact place (its chapter from the saved locator, else the percentage), the time left at
  the reader's own pace, when it was last open, and the progress drawn as a bar. The whole card opens the
  book at the saved page; the long press is the same About sheet every cover has. One book on purpose —
  the newest unfinished one, so a finished or missing newest book steps aside for the next loop. The Continue
  reading shelf below is unchanged. `AppSettings.resumeCard` (default on; a settings file with no key reads
  as on) with a switch in Settings → Library; off restores the library exactly as it was. Measured on the
  shot harness: at 64dp the generated cover's own title wrapped mid-word, so the card's cover is 84dp and
  compact (colour, no artwork text), and its progress bar's box was 5dp holding an 8dp top pad — it drew
  nothing — now 13dp.
- **Finishing says so.** Reaching ≥99% records the finish and toasts once per open: Finished, or Finished
  with a Next in series action when the next volume (same series string, smallest higher index, present and
  not missing/broken) is in the library — it opens at its own saved place. `ReaderWriter.savePosition`
  returns the moment (end reached, not already FINISHED), so the toast and the record share one rule.
- **Read again.** A finished book reopened at its end locator and stayed FINISHED however far back the
  reader went; its About sheet said Continue reading at 100%. The finished book's primary button is now
  Read again (`EXTRA_RESTART`: the saved locator is ignored for that open, not deleted), and the first save
  away from the end flips FINISHED back to READING.
- **The record counts finishes.** `ReadingStats.finished` was persisted and round-tripped but never written;
  Stats computed its finished count live from statuses, so a hand-marked book inflated it and a re-read
  toggled it. `recordFinished` is idempotent, called at the end-of-book moment and from Mark as finished;
  the displayed count is `record ∪ live FINISHED`, so it never goes backwards for books finished before
  the record existed, and un-marking does not un-count.

**Verified:** `tools/gate.sh full` — BUILD SUCCESSFUL, **440 tests, 0 failures** (381 ran, 59 skipped,
all Shots), lint 0 errors; translations 480 keys in parity across six locales. `:app:assembleRelease` signed
with the same CN=Kairn key (SHA-256 `69086f40…`), signed locally at 6,557,032 bytes;
badging reads `app.kairn 34 / 1.3.0`. New coverage: `ModelsTest` (resumeCard round-trip + missing-key default),
`LibraryScreenUiTest` (the card names the chapter and opens the right book), `StatsTest` (record-once),
`BookDetailSheetUiTest` (Read again, no Continue); shots `library-resume` and `book-detail-finished` read
pixel-by-pixel. **Not measured:** no device pass — the toast's position and the next-book handoff are
geometry and JVM composition, not a hand on a phone; the restart open (page one) is proven by the intent
path, not by watching the navigator land. The 1.0.0 cast gate (one chapter with `KairnPerf: tts gap`) and the
AGP 9.1 migration still stand as they were: the migration is done on `agp-9.1` but based on the 1.0.5 tree;
it gets its own rebased release with a device pass.

## 1.3.1 — released 2026-12-19

Version 35. A motion pass over the controls that flip state: an icon swap crosses its two glyphs instead of
snapping, the chapter bookmark answers a tap with one pulse, and the book-detail blurb expands where it
stands.

- **Icons that flip state cross instead of swapping.** `SwapIcon` (`ui/kit/Motion.kt`) puts the outgoing and
  the incoming glyph through `AnimatedContent` — a 90 ms crossfade with a 0.74→1 scale in the same box — so
  BookmarkAdd→BookmarkRemove, VolumeUp→Pause, the auto-scroll marker, the More chevron and the grid/list
  switch read as one control changing state, not two pictures. `KIconButton`, `ModePill`, `ReaderTool` and
  the reader's More chevron draw through it. No blur: `Modifier.blur` is API 31+ only and reads as nothing
  at a 20dp glyph.
- **The bookmark answers a tap.** `Modifier.confirmPulse` scales the chapter-bookmark button 1→1.16→1 on
  the release spring when its state flips. Keyed to `ui.chapterHref`, so turning into a chapter that
  already carries a bookmark resets silently, and the first composition never pulses. Drawn with
  `drawWithContent` + DrawScope `scale`, not a graphics layer: the same pixels, and a draw pass the JVM
  test can read back.
- **The blurb opens in place.** Book detail's description uses `animateContentSize(Motion.size)`, so More
  grows the same paragraph to its full height instead of swapping four lines for twenty in one frame.
- **Docs.** The 1.3.0 release notes and the 1.3.0 section above carried a few literal `\u2014`-style
  escapes instead of the characters they stand for (the same escapes are in the published 1.3.0 release
  body, which is left as published); corrected here.

**Verified:** `tools/gate.sh full` — BUILD SUCCESSFUL, **443 tests, 0 failures** (384 ran, 59 skipped, all
Shots), lint 0 errors; 49 test classes; translations 480 keys in parity across six locales (no new
strings). `:app:assembleRelease` signed with the same CN=Kairn key (SHA-256 `69086f40…`); badging reads
`app.kairn 35 / 1.3.1`. Local build: `Kairn-1.3.1.apk`, 6,573,420 bytes, md5
`5d0c676ce970a304ed45846046e7d70a`, sha256
`0ddede945b9add92362f60885d27baef7ae51a75bafd22ec1b98ddd199399bdb`. New coverage: `MotionKitUiTest`
with the clock stopped — the swap draws both glyphs mid-transition and one after; the pulse grows the
drawn square and comes home; a first composition does not move. Shots `reader-dark` and
`book-detail-finished` re-rendered (OCR of the reader chrome: title, chapter, 0%, Contents, Read aloud,
More); `vision_analyze` was rate-limited during the pass, so no by-eye read. **Not measured:** no device
pass — the crossfade's 90 ms and the pulse's spring are JVM composition and drawn pixels, not a hand on a
phone.

## 1.3.2 — released 2026-12-20

Thirteen commits past 1.3.1, all under the hood: search extracts the book once and dumps from memory,
the read-aloud chapter split happens in preload instead of on the tap, positions are one cache parse
per book per process, and the cover colour is memoized per reader. The final three commits are the
second comment audit: one stale line fixed, all twenty-two design decisions now in `docs/adr/` (0001–0022).

**Verified:** `tools/gate.sh full` — BUILD SUCCESSFUL, **443 tests, 0 failures** (384 ran, 59 skipped, all
Shots), lint 0 errors. `:app:assembleRelease` signed with the same CN=Kairn key (SHA-256 `69086f40…`);
badging reads `app.kairn 36 / 1.3.2`, four ABIs. Local build: 6,573,416 bytes, md5
`4e2575b1c50b2467b8623db9768338f7`, sha256
`4c40612eb273af8a8b1ffeeb6cd51083a38149600c6e2ac977d7253cf05767a2`. **Not measured:** no device pass — the
search and preload changes are JVM-proven rides on the existing paths, not hand-on-phone timings.

## 1.3.3 — released 2026-12-20

Four small motion changes, mapped from a set of reference transitions onto the places Kairn already
had cousins for them: a plain toast message now waits behind the pill showing (so an Undo is not
dropped by a download finishing), notes rows fold into their gap on delete (`animateItem`), the seek
bar's percent and time-left roll via `AnimatedContent`, and a page-tone pick wipes the new page
colour out from the tapped swatch. The web-view page cannot clip to the disc, so the page repaints
underneath and the disc's edge reads as the colour arriving.

**Verified:** `tools/gate.sh full` — BUILD SUCCESSFUL, **444 tests, 0 failures** (385 ran, 59 skipped, all
Shots), lint 0 errors, comment ratchet pass (4100 comment lines, none above baseline). `:app:assembleRelease`
signed with the same CN=Kairn key (SHA-256 `69086f40…`); badging reads `app.kairn 37 / 1.3.3`, four ABIs.
Local build: 6,573,416 bytes, md5 `39585ba2781c433c349650c6e0df458f`, sha256
`e84709df8a63699eca3834e4f5a4188f361f3cb38c7c235ef1baba6e10134b88`. New coverage: `ToastPillUiTest`
proves a plain message waits behind an Undo pill (red with the queue disabled). **Not measured:** no device
pass — the motions are JVM composition, not a hand on a phone.

## 1.3.4 — released 2026-12-31

The UI checklist pass: ten interaction rules (Postel's Law, recognition over recall, the labor illusion,
inline validation, progressive disclosure, skeleton screens, optimistic UI, the 0.1 second rule, the default
effect, uncertain waits) checked against the screens, six commits. New: catalog addresses are cleaned before
save and validated at the field, the last five searches become chips under an empty search box, "Opening
book…" and "Loading catalog…" name their step, placeholder covers and rows show on a first library load and
catalog page, and a backup prints its percentage beside the bar. Rules 5, 7, 8 and 9 were already in place;
rules 1 and 4 had no field before.

**Verified:** `tools/gate.sh full` on `76d6dff` — BUILD SUCCESSFUL, **450 tests, 0 failures** (391 ran, 59
skipped, all Shots), lint 0 errors, comment ratchet pass (147 files, 4098 comment lines, none above
baseline). `tools/check_translations.py` 484 keys in each of six locales. `:app:assembleRelease` signed with
the same CN=Kairn key (SHA-256 `69086f40…`); badging reads `app.kairn 38 / 1.3.4`, minSdk 26, four ABIs;
`aapt2 dump strings` finds the four new strings. Local build: 6,592,560 bytes, md5
`4889ce2e7963c96578724c771d150050`, sha256
`834e28cb5bf1b26544c84ced1846821aa3b7aaf80a38d52874853f3b085c1de3`. **Not measured:** no device pass — the
skeletons were asserted in Robolectric, not looked at on a phone.
