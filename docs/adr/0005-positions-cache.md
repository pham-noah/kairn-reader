# ADR 0005 — The positions cache

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/PositionsCache.kt` → `class PositionsCache`

positions() walks the whole publication to measure it, which costs seconds on a real book and
returns the same answer every time the same file is opened. One gzipped JSON list per book
(`filesDir/positions/<id>.json.gz`), so only the first open of a book pays.

Validity is the book id (a content hash) plus the file's size and mtime, the same stamp
SearchIndex uses. The reader's own settings are deliberately not part of the key: Readium's
positions come from the publication's content, not from how it is laid out here. Measured with
text at 100% and then at 242%, the same book returned 212 positions both times. `FORMAT` is
bumped only when Readium's own way of counting positions changes.
