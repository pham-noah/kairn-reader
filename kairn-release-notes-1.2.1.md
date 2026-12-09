**Kairn 1.2.1** — the status filter becomes one track you can tell is chosen, the dark theme stops looking like
the light one with the blur switched off, and the library's header stops shouting. Plus the crash in in-book
search, which is the reason this release exists at all.

This is the work that 1.2.0 stopped ten commits short of. 1.2.0's own notes still describe it, because it was
written from the tree, not from the build; the build is what shipped. Everything below is what changed since.

### New

- **Want, Reading and Finished are one segmented track** on one line, three equal cells with their counts,
  instead of three chips that measured their own words — at 1.5× on a 360dp phone, "Finished" used to wrap the
  whole row to a second line. A cell cannot wrap now. The chosen cell wears the same near-white pill and dark
  ink as the shelf chip above it, so the control that says which books you are looking at is visible; the glass
  track gained the hairline its well never had over a sheet's panel. A shelf stays a chip: it is a different
  axis, and a fourth cell would squeeze three words into quarters.
- **Solid is its own material.** The dark theme reused the glass palette, so it read as the same grey with the
  blur switched off. It has its own tones now — near-black page, `#1C1C1E` card, `#3A3A3C` hairline — with the
  wash at 45% behind them, so the tint is a ground note instead of a green wall with black tiles on it.
- **`object Motion`** states the six specs the app actually needs — damping ratio and response, the way Apple
  writes them — and converts once. Press, the cover swell, the lens sheet's open and its two grab-back springs,
  the tab pill and its crossfade, toasts, the scroll scrim, the slider knob and the reader's two bars all read
  from it, so no two interactions disagree about what 200ms feels like any more.
- **The library header lost its furniture.** The mark beside the 30sp title is gone; the four 44dp circles
  (select, search, add, view mode) are glyphs in a 48dp tap box; Add moved into the toolbar, where importing a
  book belongs — it is a screen action, not a property of the list under it. The empty library no longer draws
  its mark twice, and Collections dropped the 44dp disc around its own Add, so the two tabs agree on what a
  header action looks like.
- **The backup nudge is a row**, not a card with a filled button above every book: glyph, sentence, text link,
  dismiss. The accent is spent on the one thing in it that can be pressed.
- **Landscape has been looked at.** Three shots at 891×411 — the library, the reader, the display sheet — the
  first images in the file wider than they are tall. The library keeps its adaptive grid (eight columns on a
  rotated phone) and the filter keeps its three cells and their counts.

### Fixes

- **The in-book search sheet no longer crashes.** Two hits inside one paragraph shared a locator progression, so
  `href#progression` was not a unique key and the list threw while laying out. The key is the hit's position
  prefixed with its chapter now, and "show more" appends, so an index stays with its row. Reopening the sheet no
  longer prints "Type at least three letters" under three visible results, the chapter label prints once instead
  of three times, and the rows align to the sheet's edge instead of 4dp inside it.
- **Two rows that collapsed under large type.** The backup nudge turned "Back up now" into a bare, unnamed
  upload glyph — now it drops to its own line in words. Grid titles reserve two lines so authors line up across
  a row, while list rows keep one, because a reserved line in a stacked list is a hole above every author.
- **Finnish and Japanese stopped calling a half-read book finished.** The percent-read string named the book's
  state, and `luettu` / `読了` are the same words as the Finished filter: a book at 42% announced itself as
  finished, directly above a filter offering to show the finished ones. Finnish is a bare `42 %` now, Japanese
  `読了率42%` — the rate, not the state. Spanish and Vietnamese read as participles, so they were left alone.
- **The accent stopped being spent on things that do not act**: onboarding's three ticks are muted and its
  progress dots moved down beside Next instead of beside Skip; the empty library's two equal filled buttons
  became a line and a link; Collections' "+ Tag" chip was the one chip in its row without a fill.

### Also

- A 46dp cover keeps its colour and drops its generated title, which at that width was a 7sp label broken every
  two or three letters next to the row's own title.
- The reader's page can be looked at, as a review copy: `tools/reader-page.py` draws it as plain HTML from the
  numbers the app hands Readium plus ReadiumCSS's own defaults — 16px at the default preset, 20px gutters,
  line-height 1.5, hyphenation. It measures 51 characters a line at 411dp, and all three presets land in the
  32–52 band a phone reads comfortably. The WebView still decides the last pixel.
- Under the hood, and invisible in use: the reader's tap bands and volume rocker are one rule each
  (`ReaderLogic.tapAction`, `ReaderLogic.volumeTurn`) with twelve JVM tests behind them, and the search scan
  moved out of `SearchIndex` so a host-JVM bench can time the app's own words instead of a copy.

**434 unit tests, 0 failures** (377 run, 57 skipped — the screenshot benches), lint clean.
