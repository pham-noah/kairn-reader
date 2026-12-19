**Kairn 1.3.1** — a motion pass over the controls that flip state: an icon now crosses from one glyph to
the other instead of snapping, the chapter bookmark answers a tap with one pulse, and a book's blurb opens
where it stands instead of jumping to its full height.

### Changed

- **Icons change in place.** Anything that means two things on one button — the chapter bookmark, read
  aloud's play and pause, the auto-scroll marker, the More chevron, the library's grid/list switch — now
  fades and scales in the same box over 90 ms, so it reads as one control changing state rather than two
  pictures swapping between frames. Every icon button in the app draws through the same swap, so the
  rhythm is one rhythm everywhere.
- **The bookmark answers the tap.** Adding or removing a chapter's bookmark gives the icon one small pulse
  as its state flips — the same rebound a released button has. Turning into a chapter that already
  carries a bookmark does not pulse: only your tap does.
- **The blurb opens where it stands.** In a book's About sheet, More grows the description to its full
  height in place instead of replacing four lines with twenty in one frame.

### Also

- The rest of the motion checklist already held and was left as it was: 48dp tap targets, the reader's
  overflow behind More, state flipping on the tap itself, and the lensed sheet.

**443 unit tests, 0 failures** (384 run, 59 skipped — the screenshot benches), lint 0 errors.
