# ADR 0001 — The app's motion, in one place

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/kit/Motion.kt` → `object Motion`

Apple's spring parameters are *damping ratio* and *response*; Compose takes damping and
stiffness. At unit mass they are the same curve, with stiffness = (2π / response)² — so every spec below is
written the way the design language states it and converted once, here, instead of being
guessed at call sites as `tween(240)`.

Which one, and why:

- `chrome` — anything the user is steering or that arrives while they are looking at it (bars,
  filters, a pill behind a tab). Critically damped: no overshoot, because nothing flung it.
- `sheet` — a sheet, which usually arrives on a gesture and can be grabbed back. Damping 0.8
  is Apple's own drawer row; the small bounce is earned by the drag that opened it.
- `release` — the far side of a press. A hint of overshoot (0.7) is the "liquid" in a button
  rebound; a pressed control that returns dead flat feels like a checkbox.
- `pressDown` — the near side. 90 ms tween, not a spring: the finger is still on the surface,
  and a spring would keep moving under it.
- `settle` — something finding its place after a layout change.
- `fade` / `tab` — short opacity and offset changes where a spring's settle time would be
  slower than the interaction it decorates.

A literal `tween(...)` or `delay(...)` at a call site is the defect this file exists to remove:
it makes the feel unauditable and drifts per screen until nothing shares a rhythm.
