# ADR 0019 — Tap zones: which page a tap falls on

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderLogic.kt` → `tapAction(...)`

Which page a tap falls on, from where it landed.

The rule was written out twice in the reader's tap listener - once for scroll mode and once
for paging - and neither copy had a test, so the split, the boundaries and the RTL mirror were
only ever checked by hand on a phone. It is arithmetic, so it lives here and runs on the JVM.

Scroll mode has no pages: the middle is the only zone that exists while the chapter actually
scrolls. A chapter too short to scroll keeps its edges live, because a tap that can only raise
the bars is a dead page. A boundary belongs to the middle - a tap exactly at 30% is not the
edge.
