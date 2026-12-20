# ADR 0016 — The bars fold away after four seconds of no touch

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderScreen.kt` → the auto-hide effect in `ReaderScreen()`

A bar that never leaves sits on the last two lines for the whole chapter. Four seconds after
the last touch it folds away; a tap, a flick or a page turn bumps ui.touches and the count
starts over. A sheet being up means someone is using the chrome, so nothing folds under their
finger.

A thumb on the seek bar is use. It used to count as none, so a slow seek - or one begun just
before the clock ran out - had the bar slide out from under the finger: the gesture was
cancelled and the seek thrown away mid-drag. While a seek is in flight the fold is off
entirely, and any hide clears the flag so a seek interrupted by one cannot leave the bar pinned
open for good.
