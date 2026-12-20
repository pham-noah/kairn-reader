**Kairn 1.3.3** — four small pieces of polish from the "high-craft transitions" worth having: a message no longer steals an Undo's moment, deleted notes fold away instead of the list jumping, the progress numbers roll instead of flicking, and a new page tone spreads out from the swatch you tapped.

### Changed

- **Messages wait their turn.** A plain message said while another is on screen now waits behind it instead of replacing it. Deleting a highlight no longer loses its Undo because a download finished a second later; the waiting message appears when the pill showing now leaves.
- **Deleted notes fold away.** Removing a highlight or note from the list now folds the row into its gap and slides the rest up in one motion, instead of the row vanishing and the list jumping.
- **The progress numbers roll.** The percentage and time-left on the seek bar roll into place instead of swapping in place when you turn a page, so the change reads as movement rather than a flicker.
- **A new page tone arrives like ink.** Picking a page tone in Display now spreads the new page colour out from the swatch you tapped, instead of the whole page changing in one frame. The book text itself is drawn by Readium's web view, which repaints in the new tone straight away underneath — so what you see is the colour arriving, not the words being clipped to a circle.

**444 unit tests, 0 failures** (385 run, 59 skipped — the screenshot benches), lint 0 errors.
