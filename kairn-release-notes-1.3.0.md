**Kairn 1.3.0** — the book you were in, at the top of the library, named where you left it; finishing a
book says so and offers the next one; a finished book is read again from the start instead of resumed at its
last page. Plus a reading-record defect an audit found in passing.

### New

- **One open loop at the top of the library.** The most recent unfinished book gets a full-width card above
  the shelf and the grid: cover, title, the exact place — its chapter from the saved locator, else the
  percentage — the time left at your own reading speed, when you were last in it, and the progress drawn as
  a bar. The whole card is the door back in at the saved page; the long press is the same About sheet every
  cover has. One book on purpose, and the newest unfinished one: a finished or missing newest book steps
  aside for the next loop, so there is always exactly one place to go back to. The Continue reading shelf
  below is unchanged and carries the rest. A switch in Settings \u2192 Library turns it off; off restores the
  library exactly as it was. Shown, not explained: the card says where you stopped before you have to
  remember.
- **Finishing a book says so.** Reaching the end toasts Finished — and when the next volume of the series is
  already in your library, the toast carries a Next in series action that opens it at its saved place. The
  finish is noted once per open: paging back to the last page does not toast twice. No next volume, no
  action needed — the library's Resume card is already pointing at the next unfinished book.
- **A finished book is read again, not continued.** Its About sheet's primary button was Continue reading,
  which reopened it at its own end. It is Read again now, and opens at page one. The first position save
  away from the end flips the book back to Reading, so the shelf can offer it again.

### Fixes

- **Your reading record now counts finishes, not statuses.** `ReadingStats.finished` was persisted and
  round-tripped but never written: the finished-books count in Stats was computed live from book statuses,
  so a book marked finished by hand inflated it, and a re-read toggled it. Reaching the end now records the
  finish once (idempotently — a re-read that finishes again is still one book), and Mark as finished records
  it too. The count shown is the union of the record and live statuses, so it never goes backwards for
  books finished before this shipped; un-marking a book finished does not un-count it.

### Also

- Translations: seven new strings in all six locales (480 keys each, parity checked). The audit that produced
  this release also closed the easy open items as deliberate: the AGP 9.1 / Kotlin 2.4 / Readium 3.4 migration
  (done on its own branch, based on the 1.0.5 tree) is deferred to its own rebased release with a device
  pass; vertical-text verification, a bundled dictionary card, and the F-Droid resubmission stay as they were.

**440 unit tests, 0 failures** (381 run, 59 skipped \u2014 the screenshot benches), lint 0 errors.
