# ADR 0006 — Open prefetch: one book, opened before the reader exists

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/OpenPrefetch.kt` → `object OpenPrefetch`

Tapping a cover starts an Activity, and that Activity then asks Readium to open the file - two
pieces of work with nothing in common, run one after the other, so every open cost the sum.
Warming the publication at the moment of the tap runs the open underneath the Activity launch
instead of after it, and the reader takes the book that is already open if one is waiting.

Exactly one book is warmed at a time and exactly one take succeeds: the entry is removed on
take, so a publication can never be handed to two readers, and a tap that never becomes a reader
is closed here instead of holding a zip handle for the life of the process. Everything is
best-effort - a failed warm just means the reader opens the book itself, exactly as it did
before.
