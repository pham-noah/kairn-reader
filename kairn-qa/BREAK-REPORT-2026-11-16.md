# Kairn 1.0.0+ — whole-app pass (2026-11-16)

Started from a reader's report of one small thing: the toast after bookmark/unbookmark said its piece and then
would not leave, would not drop when the bars hid, and a swipe on it turned the chapter instead. That turned out
to be one instance of a pattern, so this pass followed the pattern through the whole app and then swept the
surfaces that no test had ever drawn.

**Verdict before fixes:** the book itself was never at risk — no parser, no store path, no hostile input. What
broke was *chrome and the build*: five overlays and gestures that assumed the bars never move, and a test suite
that had not compiled from clean since 1.0.0.

**Status now: 15 defects and holes closed, 294 JVM tests green (was 261 — see finding 7), lint 0 errors /
8 warnings / 0 hints (was 12 + 3), the debug APK and the instrumentation suite both compile from scratch,
translations 429 keys × 6 locales in parity. The eight remaining warnings are one dependency wall, mapped
below.**

**Not covered:** no phone and no emulator on this machine, so nothing here hears the TTS engine, talks to a real
Calibre server, renders Readium's WebView, rotates, or inspects a pixel.

---

## The pattern: chrome that moves, and gestures that assume it doesn't

### 1. The toast pill had a fixed 200dp offset and could not be dismissed — FIXED
`ui/ReaderScreen.kt`, `ui/kit/Overlays.kt`, `ui/ReaderActivity.kt`

`padding(bottom = 200.dp)` is right while the bottom bar (167dp + inset) is up and hangs in the middle of the
page the moment the bars hide — measured **567dp down a 780dp page**. A swipe on the pill was worse than
nothing: the Activity's swipe gate only excluded the bar (`ev.y < chromeTopPx`), so a flick that started on the
pill armed the chapter swipe and then swallowed the `ACTION_UP` before Compose saw it. The chapter turned and
the button never got its gesture.

Fix: the pill follows `ui.bars` (bar height while drawn, navigation inset when hidden), supports
swipe-to-dismiss (80dp, follows the finger, consumes the drag), and reports its band so the Activity can tell a
swipe meant for it from a page turn. Tests: `ToastPillUiTest` (7), both failures watched red first.

### 2. The top bar was inside the page-turn band — FIXED
A horizontal drag starting on the back arrow or the bookmark button paged the chapter and starved the button.
The bar now publishes its bottom edge, and the rule lives in `ReaderLogic.flickPagesFrom` — a pure function with
a plain-JUnit test (`FlickZoneTest`, 6 cases) instead of logic nothing could call.

### 3. The footnote card collided with the bar — FIXED
Pinned at `bottom = 150.dp` against a 167dp bar: the card's own bottom **33dp sat behind the bar**, and the Close
button cleared it by 3dp. Now on the same `chromeBottomPad(ui.bars)` as the pill.

### 4. The pill would have covered the footnote card's Close button — FIXED
Moving it to the front introduced that, so it now adds the card's measured height and stacks above it, and the
pill is the last child of the Box so it draws over the chrome instead of behind it.

### 5. The jump-back pill floated in full screen — FIXED
`statusBarsPadding() + top = 70.dp` was 3dp clear of a 67dp top bar and 70dp of nothing when the bars hid
(82dp → 20dp). It follows the chrome now like everything else.

## Finding 7: the test suite had not compiled from clean since 1.0.0 — FIXED

`ReaderActions` gained `setCastEnabled`/`setCastVoice` in `a60fc02` (1.0.0) and two fakes were never updated:
`ReaderScreenUiTest.NoActions` and the androidTest `ReaderScreenTest.FakeReader`. Both compiled here only because
stale `.class` files from an earlier build survived and Kotlin incremental compilation never revisited those
files — so a *fresh clone or CI* failed at `:app:compileDebugUnitTestKotlin` before a single test ran, while this
machine reported "253 tests, 0 failures".

Consequences, both real:
- `ReaderScreenUiTest` (7) and `ScreensUiTest` (3) had **never executed here**. They pass.
- **CI has been red on every push since 1.0.0, and the 1.0.0 tag was published that way.** The mirror's run
  `43262924087` fails with exactly this error.

Fix: both fakes updated, and `compileDebugUnitTestKotlin` + `compileDebugAndroidTestKotlin` re-run with
`--rerun-tasks` to prove a cold compile. The suite is 294 tests now, and the count going *up* is the evidence.

**CI on the development repo is blocked for a different reason, and it is not code:** that repo is *private*, so
its jobs bill, and every push since 2026-11-16 fails in **3 seconds** with no steps — *"The job was not started because recent account payments have failed or your spending
limit needs to be increased."* That is the GitHub account's billing, actionable only by the account owner. Until
it is cleared, nothing about this repo is being tested on GitHub.

## Finding 8: twelve surfaces were never composed — CLOSED

Every reader sheet is composed inside `KSheet`, a `ModalBottomSheet`, which is a Dialog: under Robolectric the
body never lays out. Onboarding, collections and backup had no test at all. `StatsSheet` and `UpdateSheet` also
kept their bodies inline, so their state machines had never been drawn.

- New `WholeAppUiTest` (15 tests) draws onboarding, collections, backup, all six sheet bodies, and hostile data:
  **500 marks × 20 000-character quotes and notes, 40 search hits × 16 000-character highlights and
  6 400-character chapter titles, a 60-speaker cast, a full week of stats, and a 3 200-character release body**.
- `StatsSheet` and `UpdateSheet` now delegate to `StatsContent` / `UpdateContent` (the `BookDetailContent` rule
  from the skill, applied where it was missing), so the numbers and the six update states are asserted for real:
  *"0 min" twice for a new reader, "1 min" today and "All time: 13 h 4 min across 2 finished books" for a full
  week, "Checking…" through "Install" for the updater.*

## What held up

- The whole data layer, re-run: hostile OPF, OPDS, zip bombs, `file://` doctypes, `../../escape` ids, 1 000-voice
  casts, corrupt settings, the transfer server's raw sockets — all still refused by the probes from the 1.0.0
  pass.
- `ReadingStats` against a corrupt `stats.json`: bad day keys are never parsed (lookups are by generated key),
  non-positive minutes are dropped on read, and the chart divides guarded by `best <= 0`. No crash path.
- `LibraryScreen`'s `derivedStateOf` filters read `currentShelf`/`status`/`query` **inside** the lambda (the
  known stale-capture trap), and the `LibActions` holder uses `rememberUpdatedState` for the one callback it
  captures. Clean.
- Every `LazyColumn` that removes rows keys them (`key = { shown[it].id }`, `key = { it.id }`), so deleting a mark
  cannot hand its state to the next row.
- Translations: 429 keys in parity across en/es/fi/ja/vi/zh-rCN, plurals and format arguments included.
- Lint: 12 issues, all of them dependency-version advisories (`NewerVersionAvailable`, `GradleDependency`,
  `AndroidGradlePluginVersion`). No code finding.
- `check_translations.py` and the two cold compiles are now CI steps... except that CI cannot start (see above).

## The dependency advisories: four fixed, eight cannot be, and why

The twelve lint warnings were all "a newer version exists", plus three `AutoboxingStateCreation` hints. Cleared
in this pass: Gradle 8.14.7, coroutines 1.11.0, org.json 20260814, Robolectric 4.18, and the three hints
(`mutableLongStateOf` for a book's size, `mutableIntStateOf` for the catalog's progress and import count). The
four CI actions moved off the deprecated Node 20 line (checkout v7, setup-java v6, cache v6, upload-artifact v7).

The remaining eight are one wall, measured rather than assumed:

| dependency | newest | what stops it |
|---|---|---|
| core-ktx 1.19.1, appcompat 1.8.0, fragment 1.9.1, activity-compose 1.13.0, lifecycle 2.11.0 | 2026 train | require **AGP 9.1.0+** |
| readium-shared / streamer / navigator 3.4.0 | 3.4.0 | requires **compileSdk 37** *and* pulls androidx.core 1.19.0, so also AGP 9.1 |

Chain walked, in this order: AGP 8.13.2 + compileSdk 37 still refuses at `checkDebugAarMetadata` because Readium
3.4.0 drags in `androidx.core:1.19.0`; AGP 9.5.1 refuses to apply `org.jetbrains.kotlin.android` at all (AGP 9
registers its own `kotlin` extension — built-in Kotlin); `android.builtInKotlin=false` then needs
`android.newDsl=false` (Google's stated bypass) before KGP can apply; with that, Kotlin 2.2.10 cannot read
Readium 3.4.0's **Kotlin 2.4** metadata, so KGP has to go to 2.4.21 + Compose plugin 2.4.21 + Compose BOM
2026.09.00 (with `material-icons-extended` pinned at 1.7.8, since that artifact stopped shipping with the BOM);
that combination finally compiles and then dies in the Compose IR extension with `IrGenerationExtensionException:
Invalid file path`.

That is a toolchain migration with its own verification cycle (and a device pass, because Compose 1.7 → 1.9 is a
runtime change), not something to ride along inside a bugfix release. Reverted; the tree is on the verified
AGP 8.11.1 / Kotlin 2.1 / Readium 3.0.0 state. The next pass should start there, on a branch, and expect those
eight warnings to disappear only when it lands.

## Left deliberately

- **The jump-back pill is pageable.** It now sits in the bottom stack (action above message), where a swipe from
  under the finger is what a reader expects, and it clears itself in 6s. Blocking a 48dp band there for the sake
  of uniformity would be worse than the bug.
- **Nothing about the CI actions.** The four Node-20 deprecations were cleared (checkout v7, setup-java v6,
  cache v6, upload-artifact v7) and proven on the mirror: run `43861381938`, green in 5m58s.

## Where the next pass should start

1. **A device pass, when there is one.** Everything in this report is geometry measured on a 360×780dp Robolectric
   screen and asserts nothing about how it *feels*. `KairnPerf: tts gap` is still the number that decides the
   cast.
2. **`ReaderActivity.dispatchTouchEvent` only knows bands that have been published to it.** A new interactive
   overlay inside the reading area will page the chapter from under itself until it publishes its band too; the
   rule is `ReaderLogic.flickPagesFrom` and it is one test away from being enforced.
3. **The gesture surface has no test at all** — `dispatchTouchEvent`, the tap zones (30/70 split), the volume-key
   paging and auto-scroll hold are all device-only. `FlickZoneTest` covers the rule, not the wiring.
4. **CI on the development repo** — clear the billing to get jobs there again. The mirror is green as of
   `327f346` (2026-11-16), with the new action versions, so the free path is proven; the private one is not.
