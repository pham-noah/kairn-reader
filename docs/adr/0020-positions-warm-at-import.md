# ADR 0020 — Positions are measured at import, not at first open

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/Library.kt` → `measurePositionsLater(...)`

Measures a book's positions straight after import, while nobody is waiting for a page.

This is the last of the open cost. The reader no longer waits for the measurement, but the
first open of a book that has never been measured still had to run it afterwards, behind the
page - so the footer's percentage arrived late on exactly the books a reader is most likely to
open next: the ones just added. The import already opens the zip to count words; this opens it
once more, in the background, and the first open then takes the same cached path as every
other. Failure is silent: the reader still measures on demand.
