<img src="docs/readme/cover.png" alt="Kairn — an offline EPUB reader for Android. A library of book covers on one screen, a black-on-black reading page on the other." width="100%">

**An offline EPUB reader for Android.** Your library, your notes and your place stay on your phone.

<p align="center">
<b>English</b> · <a href="README.es.md">Español</a> · <a href="README.fi.md">Suomi</a> · <a href="README.ja.md">日本語</a> · <a href="README.vi.md">Tiếng Việt</a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p>
<a href="https://github.com/pham-noah/kairn-reader/releases/latest"><img alt="Latest release" src="docs/readme/badge-release.svg"></a>
<img alt="Android 8.0 or newer" src="docs/readme/badge-android.svg">
<img alt="444 tests, 0 failures" src="docs/readme/badge-tests.svg">
<img alt="Apache-2.0" src="docs/readme/badge-licence.svg">
<img alt="No telemetry, no account, no Play Services" src="docs/readme/badge-telemetry.svg">
<a href="https://discord.gg/tz42eZyNtD"><img alt="Discord" src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&labelColor=555&logo=discord&logoColor=white"></a>
</p>

<p><a href="https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk"><img alt="Download Kairn 1.3.3 — signed APK, 6.3 MB" src="docs/readme/button-download.svg"></a></p>

Kairn reads the books you already own. No account, no subscription, nothing to import into: point it at a
folder, or let it find the EPUBs already on your device. Android 8.0 or newer.

| **Your books stay yours** | **Read aloud, properly** | **Built to be checked** |
| --- | --- | --- |
| Books are identified by their content, so renaming or moving a file keeps every highlight and your place in it. Positions, notes and settings are plain files in the app's folder, one per book — nothing to export, because nothing is hidden. | The phone's own text-to-speech reads from where you are into the next chapter, gives each name in a chapter its own voice, marks the sentence it is speaking and keeps reading with the screen locked. 0.6× to 2.0×, per book. | 444 tests run on every change, the instrumented suite runs on a real device, and [SPEC_STATUS.md](SPEC_STATUS.md) records what was measured, on what, and when — including the numbers that went the wrong way. |

<p align="center">
<img src="docs/readme/library.png" width="29%" alt="The library on a dark theme: a Library header, filter chips for All, Want, Reading and Finished, a Continue reading shelf showing Pride and Prejudice at 6%, and a three-across grid of covers with a books-and-sort bar underneath.">
<img src="docs/readme/reader.png" width="29%" alt="The reader showing Pride and Prejudice in black on true black: the chapter text filling the page, and a foot bar with the book's name, 8 h 32 min left, a progress slider and the More and Read aloud buttons.">
<img src="docs/readme/library-ja.png" width="29%" alt="The same library with the app set to Japanese: the header reads ライブラリ, the chips 読みたい 0, 読書中 1 and 読了 1, the shelf heading 最近読んだ順, and each cover carries its progress as 10%読了 and 42%読了; the book titles stay in their own languages.">
</p>

<p align="center"><sub><b>Left:</b> the library, dark theme. <b>Middle:</b> reading on the true-black page tone — the bar at the foot
shows the time left at your own reading speed, not a page count. <b>Right:</b> the same shelf with the app in Japanese,
one of the six languages it ships in: English, Español, Suomi, 日本語, Tiếng Việt, 简体中文. All three are screenshots of
the app, drawn on the emulator the tests run on.</sub></p>

## What it does

- **Reads EPUBs, without a server in the middle.** Point it at a folder or let it scan for the EPUBs on your
  device; it opens them with [Readium](https://github.com/readium/kotlin-toolkit), on the phone, offline.
- **Reads aloud.** System text-to-speech, character voices, sentence marking that follows along, screen-off
  playback, and a sleep timer that stops at a length you pick or at the end of the chapter.
- **Keeps your place and your notes.** Highlights, notes, bookmarks, reading positions and stats — as files,
  next to the books, in a folder you can open in any file manager.
- **Finds things.** Search across titles and inside every book, cached after the first pass; contents,
  footnotes with a "back to where you were" chip, a whole-book progress slider.
- **Gets books in from anywhere.** Drag EPUBs onto a page in your desktop browser over Wi-Fi, or browse a
  Calibre content server or any OPDS catalog and pull a book down when you want it.
- **Looks the way you read.** Five page tones down to true black, three bundled typefaces, your own page and
  ink pair, auto scroll, two-page columns on a tablet, and a night schedule that decides the theme from a clock
  rather than the phone's guess.

<details>
<summary><b>Everything else it does</b></summary>

**Reading.** Page or scroll, with auto scroll at a speed you set per book; it holds still while your finger is
on the page and picks up when you lift it. Text size, line and paragraph spacing, margins, justification,
hyphenation and vertical text — per book, with one action to put a book back on your defaults and a Reading
defaults screen that decides what an untouched book opens with. Warm light; brightness for this app alone or
from the system; full screen. A time left worked out from the book's real word count at your own reading
speed. Select a passage to copy, highlight, annotate, share as plain text, or look a word up in whatever
dictionary app you already have — Share and Look up sit in the selection toolbar and either can be switched
off.

**The library.** Grid or list; a book that belongs to a series says which part it is, and Series is a sort
order that keeps a series together in its own order; a "Continue reading" shelf with each book's progress and
when you were last in it; sort, reading status, collections and tags you can rename or delete; several books
to one collection or one tag at once; watched folders; generated covers for books without one; "Open with"
from any file manager. Long-press a book for **About this book**: series, description, publisher, date,
language and file size, next to the actions that belong to it.

**Notes and backup.** Six highlight colours, notes typed on a selection and edited later, one bookmark per
chapter, a per-book list to jump from, an undo on a deleted highlight, note or bookmark, Markdown export.
Kindle highlights come in from the Kindle's own `My Clippings.txt`, placed by finding each quote in the book.
A reading record keeps minutes per day, a streak and the finished count. Backup is one zip, optionally with
the book files inside; restore merges or replaces. Point Settings at a folder once and a backup lands there
every few days on its own, keeping the newest few.

**Getting books in.** To add books from a computer on the same Wi-Fi, open the transfer page and drop EPUBs
on it from a browser; the address carries a four-digit code and nothing else on the network can reach it. A
**catalog** works the other way round: add your Calibre content server's address (or any OPDS catalog) and
browse its shelves from the phone, downloading a book only when you tap it. A username and password stay on
this phone and are left out of every backup.

**Languages.** English, Español, Suomi, 日本語, Tiếng Việt and 简体中文, switched from Settings without leaving
the app, with "System" handing the choice back to the phone. The choice survives a restart.

</details>

## How fast it opens a book

The slow part of opening an EPUB is working out where its pages begin. Kairn measures that once, on the first
open, writes the result next to the book, and every open after that skips the walk.

| What | Measured |
| --- | --- |
| First open of *Frankenstein* (78,201 words) | 3,359 ms, once — 212 positions into a 2.7 KB file |
| Second open, same book | **1,001 ms**, down from 1,440 ms before the cache |
| Dragging the slider to ~65% on a reopened book | lands on position 133 of 212 — the stored file navigates, it is not a page count |
| A corrupt cache file | measures the book again and rewrites it: slow, never broken |

A book whose cache file is missing, corrupt or stale costs one walk. Delete `PositionsCache` and the stored
lists retire themselves.

<details>
<summary><b>How those were measured, and how to check them on your phone</b></summary>

Every number above is a `KairnPerf` line from the app's own log, recorded in
[SPEC_STATUS.md](SPEC_STATUS.md) — not a stopwatch on a screen recording. The book is Project Gutenberg's
*Frankenstein* at 78,201 words; the device is the Pixel-class emulator the instrumented suite runs on, so treat
the figures as the shape of the cost rather than a promise about your phone.

    adb logcat -s KairnPerf      # positions n=… cached, openBook …ms, per book

Text-to-speech is measured the same way: the engine bind (2,855 ms on that emulator) runs off the main thread,
so the reader is usable while it happens, and the first audio of a chapter follows the chapter split by 233 ms.

</details>

## Install

**[Download the signed APK](https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk)** —
6.3 MB, version 1.3.3, Android 8.0 or newer.

Three taps: open the link on the phone, allow installs from your browser once, install. Every release is signed
with the same dedicated key, so it installs over the one before it and your library, places and settings
survive.

Once installed, Kairn updates itself: Settings › About › **Check for updates** (on by default, once a day)
offers the new APK, downloads it, checks it against the size the release publishes, and hands it to Android's
own installer.

<details>
<summary><b>F-Droid, and building it yourself</b></summary>

**F-Droid:** not in the main repository yet — it ships once the project has the history its reviewers ask for.

The release key is not in the repo and must not be lost: only it can install over an existing install. Release
assembly takes `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in a `keystore.properties` outside
this repo, pointed at with `KAIRN_KEYSTORE_PROPS`; without one it fails unless `-PallowUnsigned` is passed,
which is what CI and F-Droid build with.

</details>

## Privacy

Kairn makes no outgoing request unless you start the Wi-Fi transfer, download from a catalog you added, or
leave the update check on. Analytics: none. Crash reporting: none. Accounts: none.

The transfer server only listens — the computer makes the request, the server lives only while that screen is
open, and it will not answer without the code shown on screen. A wrong guess is made to wait, and the wait is
shared, so sixteen parallel sockets cannot walk a four-digit code in a minute.

<details>
<summary><b>Exactly what leaves the phone, and what the permissions are for</b></summary>

The update check is one request a day at most, to `api.github.com`, asking
[github.com/pham-noah/kairn-reader](https://github.com/pham-noah/kairn-reader) for its latest release. It sends
the app name and version as the user agent and nothing else — no install id, no device id, no usage. It has its
own switch in Settings; with it off, the app opens no outgoing connection at all.

`INTERNET` is requested because a socket needs it even to listen. `MANAGE_EXTERNAL_STORAGE` is optional: it
lets the scan see EPUBs already on the device, and the folder picker covers everything else.

</details>

## Under the hood

Kotlin, Compose and Readium, with no server anywhere in the path — and an open ledger of what was measured, on what, and when.

<details>
<summary><b>How it is made</b></summary>

Kotlin and Compose against SDK 36 (Android 16) with AGP 8.11.1 and Kotlin 2.1.0, and Readium Kotlin Toolkit
3.0.0 for EPUB parsing and pagination — no proprietary dependencies, no Play Services. The books live in a
folder the reader picks; everything Kairn knows about them is plain JSON beside them, written on a single
serialised IO executor so a burst of edits cannot interleave. Positions, thumbnails and the search index are
caches: each one is rebuildable from the book itself, which is why a corrupt one is slow rather than fatal.

`tools/` holds the checks: `gate.sh` runs the suite, the lint and the screens (with `JAVA_HOME` set to a JDK
the wrapper accepts, so no one has to guess), `check_translations.py` enforces key parity, format arguments and
plural categories, `round.sh` and `maestro.sh` drive the app on a device.

**The tests, today:** 444 tests in 49 classes, 0 failures — 385 of them run by default and 59 screenshot scenes
stay skipped unless `KAIRN_SHOTS=1` asks for them. That run is `tools/gate.sh full`, 2026-12-19, on the tree
that shipped 1.3.1.

    python3 tools/gate.sh quick     # the JVM suite (444 tests)
    python3 tools/gate.sh device    # the instrumented suite, on a phone or emulator
    python3 tools/gate.sh full      # tests + lint + assemble
    python3 tools/gate.sh fast      # compile only, when you just want to know it builds

</details>

<details>
<summary><b>What is next</b></summary>

**Translations.** All five are written, and each file was read against the English line by line. What they
still lack is someone who grew up with them reading the app once — a native reader on Vietnamese would be
worth having. Every user-facing string is a resource and every count is a plural, so the next language is a
`values-xx/strings.xml` away.

**F-Droid**, once the project has the history its reviewers ask for.

</details>

## Status

Young and one person's work, shipped as it became good enough to use: 1.3.3 is the current release, and every
release so far has been a real one — signed, installed over the last, with the notes saying what changed. It is
not a store app, it is not in F-Droid yet, and the translations want native readers. Those are the honest
limits.

## Thanks

[Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) (BSD-3-Clause) does the EPUB work, and
AndroidX (Apache-2.0) everything around it. Literata and Manrope are embedded copies of the faces Kairn's own
interface uses, both under the SIL Open Font License. Libron is © Nico Verbruggen, built on Readerly and
Newsreader, also OFL; its licence and copyright notice ship in the APK at `assets/fonts/`.

## Licence

Apache-2.0 — see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE).


## Working with agents

Read this README and [`AGENTS.md`](AGENTS.md) before changing anything: a pre-tool-call hook in the
maintainer's agent workspace refuses every call into this repo until both files have been read that
session. Code lookup on this tree is **CodeGraph first** (`mcp__codegraph__codegraph_explore`), with
Gortex second for impact and edit checks.
