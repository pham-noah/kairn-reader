# ADR 0012 — ReaderPrefsApplier: the wiring, not the policy

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderPrefsApplier.kt` → `internal class ReaderPrefsApplier`

R-03/R-05/R-06/R-10: everything a `ReaderPrefs` turns into - the engine's `EpubPreferences`,
the page's brightness, the theme the chrome is drawn with - in one place, so the Activity
carries the wiring and not the policy.

The mapping itself stays in `ReaderPrefsMapping` (pure, tested without an Activity). This class
only adds the two things that need a window, a navigator and a scope: when to apply, and what
to write down.

A slider emits on every drag tick, so submitting preferences to Readium and writing the book's
JSON at that rate makes the Display sheet heavy. The UI state follows immediately (`schedule`
does not touch it); the engine and the disk get the settled value `SETTLE_MS` later. `onPause`
flushes, so a quick close cannot lose the last change.
