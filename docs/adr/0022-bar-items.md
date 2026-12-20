# ADR 0022 — BarItem: what the bottom bar can show, and the order the reader arranged

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/BarItem.kt` → `enum class BarItem`

What the reader's bottom bar can show, in the order the reader arranged.

The first `MAIN_SLOTS` of the arrangement are drawn in the bar itself - any item, tool or
mode - and the rest wait behind "More". `isMode` says whether the item is a live toggle (read
aloud, auto scroll) or a door to a sheet; it does not decide where the item sits.

The setting stores what is HIDDEN and the order the reader arranged, so a bar item added in a
later release is visible and last for everyone who never opened the setting - an empty hidden
set and the default order are exactly the bar every earlier version drew.
