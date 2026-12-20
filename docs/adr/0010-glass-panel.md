# ADR 0010 — The shared glass panel recipe: a translucent fill and a beveled rim

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/theme/Surface.kt` → `Modifier.glassSurface`

The shared panel recipe: a translucent fill and a beveled rim — the edge, not the body.

A white gradient across the top of every panel was once tried and removed, and it was the
tell: every card, chip and button on screen wearing a highlight. So the light lives in the 1dp
edge only. The rim runs bright at the top-left to dark at the bottom-right, the way a pane
catches a light source above and behind the reader, and it flips for a fill that is already
light — a bright edge on a pale pill reads as a glow, a dark one as a cut.

The body stays flat on purpose. On a dark theme the depth is the surface step and the edge, and
a panel that lights itself in the middle is the one thing that made Glass read as a photograph
of glass rather than glass.
