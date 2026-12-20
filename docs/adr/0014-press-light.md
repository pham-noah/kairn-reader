# ADR 0014 — Press light: the light half of a press

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/kit/Motion.kt` → `Modifier.pressLight(...)`

The light half of a press: what the surface does while it sinks.

A band of light travels across the control once, and its rim lifts as it goes. `pressFeedback`
already answers a tap with movement; movement alone reads as a spring, and the panel it
happened to has nothing to say about the light in the room. One pass, 340 ms: a control that
keeps glowing is a notification, not a button.

It snaps back to zero on release instead of animating home - the return trip would be the same
sweep drawn backwards, which looks like the light changing its mind.

`strength` is for surfaces that are already the brightest thing on screen: the accent primary
gets 0.6, not 1, or the sweep washes it out at the exact moment the reader is looking at it.
