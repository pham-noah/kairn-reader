# ADR 0018 — SwapIcon: an icon that changes in place

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/kit/Motion.kt` → `SwapIcon(...)`

An icon that changes in place: the new glyph scales and fades in while the old fades out, both
in the same box.

A hard swap - BookmarkAdd to BookmarkRemove, VolumeUp to Pause - reads as one picture
replaced by another between two frames. Crossed over 90 ms it reads as the one glyph changing
state, which is what a toggle is saying; the box is the icon's own size either way, so nothing
around it moves while they cross. This is the icon half of the reel's "crossfade icons with
scale" rule: there is no blur, because Modifier.blur is API 31+ only and a 20dp glyph at a
pixel of blur is not a difference anyone can see.
