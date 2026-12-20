# ADR 0011 — Ambient swatch

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/kit/Controls.kt` → `KAmbientSwatch()`

Ambient swatch: the wash itself in a circle - the same blooms the backdrop paints, over the
app's base colour.

The strength is the one thing not to scale. A lead bloom lands near 19% of the base and is a
smudge at 46dp, so the dot is deliberately louder than the backdrop it stands for: its job is
telling ten choices apart, and the strip at the head of the section is the one that says what
the wash looks like at the strength the reader picked. What is NOT faked is the drawing - every
bloom sits where the screen puts it, which is how Sunset (along the bottom) and Ember (out of
the corner) stay apart when their hues are six degrees from each other.

Three choices are not a colour and take a mark instead: Custom carries the wheel it opens as a
thin ring, Match is half a wash with the bare backdrop through the other half, and Plain is an
empty circle, which is what it means.
