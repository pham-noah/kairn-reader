# ADR 0015 — R-09: reaching the end is what finishes a book

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderWriter.kt` → `savePosition(...)`

R-09. Reaching the end is what finishes a book. Saving a position away from the end of a
finished book is a re-read, so it flips FINISHED back to READING: the book is open again, in
progress, and the shelf is allowed to offer it. (It used to be left FINISHED, which meant a
finished book reopened at its own end and stayed finished however far back the reader went.)

Returns true exactly when this save is the moment the book became finished - the end was
reached and the record was not already FINISHED - so the caller can say so once, and remember
the finish in the reading record. A re-read that reaches the end again returns true again; the
record keeps the book once either way.
