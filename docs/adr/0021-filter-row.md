# ADR 0021 — Want / Reading / Finished: one control, one line

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/screens/LibraryScreen.kt` → the filter row in `LibraryScreen()`

Want, Reading and Finished are one control, on one line, the way the mockup draws them: a
single track with three equal cells and the active one a raised pill.

Three chips measured their own widths, and when they did not fit the row wrapped - "Finished"
dropped to a second line on a 360dp phone at 1.5x. A cell cannot wrap; its weight fixes it at
a third of the track, and the only thing that can give is the count. No "All" cell: the library
opens showing everything, so it could only offer a way back to where you started. Tapping the
cell that is on turns it off - the row filters, and it unfilters.
