# ADR 0013 — The read-aloud service starts in onStop, not onPause

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderActivity.kt` → `onStop()`

The foreground service belongs to reading that is out of sight, and this - not `onPause` - is
the moment the page actually leaves the screen: home, the lock screen, another app.

It cannot be onPause. onPause also runs when a dialog of our own opens over the reader - the
notification permission ask on the first play is the one that always does - and the reader is
still looking at the book then. Starting the service there would put an unearned "reading
aloud" notification in the shade and start the service for a page that never left. The device
test for this handoff caught exactly that.

A chapter still speaking keeps the service: the lock screen is the only way back into it from
here, and a notification that vanishes on pause cannot offer a Resume.
