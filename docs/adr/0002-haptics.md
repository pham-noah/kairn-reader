# ADR 0002 — Haptics: a Vibrator and three strengths

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/kit/Haptics.kt` → `class Haptics`

Three strengths, because a switch and a scroll-drag are not the same event:

- `tick` for a control being pressed - 12ms at 47% amplitude, the shortest thing a thumb reads
  as a click.
- `toggle` for a switch landing in its new position, once the value has actually changed - 20ms
  at 74%.
- `longPress` for a press that has become a gesture (picking a book, starting a reorder) - 32ms
  at full, so the finger learns the mode changed without the eye having to.

This used to go through `View.performHapticFeedback` with `VIRTUAL_KEY` and `CONFIRM`. That path
is a request, not a vibration: the system applies its own touch-feedback setting, its own
intensity, and vendor builds ignore `FLAG_IGNORE_GLOBAL_SETTING`, so on a phone with touch
feedback turned down the app felt like it had no haptics at all - the reported defect. A
`Vibrator` and an explicit `VibrationEffect` is the same buzz the app asked for at the amplitude
it asked for, and it is the only path a test can prove, because `ShadowVibrator` records what
reached the hardware while `performHapticFeedback` only returns a boolean nobody can check.

`USAGE_TOUCH` on the attributes keeps it honest in the battery and DND logs: this is a touch
response, not an alarm. Nothing here fires when the setting is off, and nothing fires from a
passive draw: haptics on scroll would be a buzz in the pocket for a page that merely moved under
the finger.
