# Kairn 1.0.0 — adversarial pass on the four new surfaces (2026-11-12)

**Verdict before fixes:** the normal reading path was not broken — no parser crashed, no hostile file got
past validation, no secret escaped. Nine defects came out of the 1.0.0 code anyway, three of them worth a fix
before release: a removed book kept its cast file, a catalog page could grow the library list without end, and
a catalog download had no free-space floor (the one way a download can damage the app, which the upload path
already refused).

**Status now: all nine fixed, 247 JVM tests green, lint 0 errors, `assembleDebug` builds.**

**Not covered:** no phone and no emulator (`emulator-check accel` has no hypervisor on this machine), so nothing
here exercises the TTS engine, a real Calibre server, Readium's WebView, rotation or gestures.

---

## Findings and what was done

### 1. A removed book kept its cast file — FIXED
`data/Store.kt:remove`

`remove()` deleted the record, the position sidecar, the cover and the thumbnail. The `cast/<id>.json` added in
1.0.0 was not in the list, so every removed book left a cast behind: shipped in every later backup, and
inherited by any future book that takes the same content id.

Fix: `castFile(id)` joins the delete list. Test:
`NewSurfacesAttackTest.a_removed_book_takes_its_cast_with_it`, **mutation-checked** — with the line removed the
probe fails.

### 2. A catalog whose "next" points at itself could grow the list forever — FIXED
`data/Opds.kt`, `ui/screens/CatalogScreen.kt`

"More" appended `page.entries` with no dedupe and no cap. A server answering the same page on every request
(harmless, common, often a misconfigured filter) made one tap an unbounded list in memory and in the LazyColumn.

Fix: `Opds.appendPage(current, page)` — dedupes on (title, link), caps at `MAX_ENTRIES = 500`, and clears
`next` once the cap is reached or a page adds nothing, so the button disappears instead of re-asking. Test:
`a_pagination_loop_cannot_grow_a_list_forever` (200 looped pages).

### 3. Nothing on the new paths was bounded — FIXED
`data/Opds.kt`, `data/EpubMeta.kt`, `data/Models.kt:Book.from`

A feed title of 1 MB, a "series" of 900 kB and a description of 2 MB were taken as written, into a record that
is written to disk and drawn in a row. Measured: a 1 MB title took 55 ms to parse and then lived in the model.

Fix: caps at the boundary — title 300, author 200, feed title 200, series 200, publisher 200, date 64, language
32, description 4000 — applied in the OPDS parse, the OPF parse and `Book.from` (a restored record is untrusted
input too). Tests: three probes, one per parser, each with a megabyte of the offending field.

### 4. A failed download could leave its partial file — FIXED
`data/OpdsClient.kt:download`

`return null` on a non-2xx response or a body past the 1 GB cap did not delete the destination; only an
exception did. The file stayed in `cacheDir` with no owner.

Fix: every null path deletes. Test: `a_download_refuses_a_phone_that_is_about_to_be_full` asserts no file is
left behind on a refused request.

### 5. A catalog download had no free-space floor — FIXED
`data/OpdsClient.kt`

The transfer server refuses an upload that would leave the phone under 64 MB; a download is the same act from
the other side and had no such guard. It can fill the disk, and a full disk is how every later record write
fails.

Fix: `hasRoom()` refuses below the same 64 MB, with the same conservative `usableSpace` guess and the same
suppression comment as `WifiTransfer`.

### 6. The backup format was platform-dependent — FIXED
`data/Backup.kt:write`

Entry names were built from `File.path`, so a non-Android JVM wrote `data\books\b1.json` while the restore path
matches on `data/books/`. Reading a Windows-made archive back returned "not a Kairn backup". Not reachable on a
phone — but an archive is a format, and a format that changes with the machine writing it is a trap for the next
reader of this code.

Fix: `replace(File.separatorChar, '/')`. Found by reading a real zip in a test, not by reading the code:
`BackupSecretsTest`, which also proves the catalog password is stripped from the archive and the cast is in it.

### 7. A pathological chapter could queue thousands of utterances — FIXED (choice, not tuning)
`ui/SpeechCast.kt`

2 000 quoted lines became 4 000 pieces queued into one `TextToSpeech` session. Attribution itself is fast
(24 ms for 2 000 quotes), so the cost is the engine's queue, not the parser.

Fix: `MAX_SPANS = 1000` — past that the chapter is a script, not prose, and it is read in one voice. Stated in
the code comment as the deliberate trade it is.

### 8. `FRODO` and `Frodo` were two characters — FIXED
`ui/SpeechCast.kt`

Speaker keys were compared case-sensitively when added, while the candidate lookup was case-insensitive: a
chapter that shouts a name once created a second slot for it.

Fix: `canonical()` matches against the cast already seen and keeps the first spelling. Test:
`the_same_name_in_two_cases_is_one_speaker`.

### 9. Two identical labels per field in the add-a-catalog form — FIXED
`ui/screens/CatalogScreen.kt`

Label and placeholder both read "Username (optional)", so the field appeared twice in a screenshot and twice in
the semantics tree — the second node is what a TalkBack user hears twice.

Fix: placeholders dropped where the label already says it. Found by the JVM composition, not by eye.

---

## What held up

Every one of these was attacked with a probe, and passed:

- **A 10 000-entry catalog** parsed in **623 ms**, entries intact.
- **A zip bomb** (a 40 MB OPF from a tiny entry) refused by the 2 MB entry cap, not loaded.
- **A doctype with `file:///etc/passwd`** in both the OPF and the feed: resolved to nothing, never reached a
  field; the probe asserts the file's contents do not appear, not merely "no crash".
- **Hrefs**: `file://`, `javascript:`, empty, and one carrying `\nHost:` are all refused; a protocol-relative
  or absolute http(s) href resolves.
- **Hostile restored records**: a 2 MB `desc`, a 2 MB `series`, `seriesIndex` of `NaN`/negative and a record id
  of `../../escape` are clipped or dropped; the record still loads.
- **A 1 000-voice cast file** capped to the slots that exist.
- **Hostile settings**: a `file://` catalog URL, an empty one and a numeric one are dropped individually while
  the theme and reading speed beside them survive.
- **A catalog named `../../escape`** stays a name: nothing appears outside the temp root.
- **The backup**: password absent from `settings.json` inside the zip, catalog present, cast present.
- The whole existing suite — reader position, marks, restore merge, transfer server, screen compositions —
  unchanged and green.

## Not covered (do not read this as a clean bill)

- **The cast has never been heard.** No device, so the voice-switch gap is unmeasured; `KairnPerf: tts gap`
  remains the number that decides it.
- **No real Calibre server** was contacted: the client's success path (redirect, basic auth, progress) is code
  that only parses and fails in these tests.
- **No pixels**: a wrong colour, a clipped label or a bad line break passes every probe here.
- **No gestures, rotation or backgrounding** beyond what the existing 60 device tests already covered before
  this pass.
