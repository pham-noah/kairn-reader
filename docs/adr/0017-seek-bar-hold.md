# ADR 0017 — The seek bar holds its released value until the reader lands

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderLogic.kt` → `seekValue(...)` / `seekHeld(...)`

What the seek bar shows while a thumb is on it, and just after it lets go.

Releasing used to drop the dragged value immediately and fall back to `bookProgress`, which is
only written when the *new* locator arrives - so every seek snapped the knob back to where it
started and then jumped forward a moment later, once per drag. The release value is held until
progress moves off the value it had when the thumb went down, or until the caller's timeout,
whichever comes first. A release at the value the book already has is not held at all: the
reader will not write a new locator for a seek to where it already is, so there is nothing to
wait for.
