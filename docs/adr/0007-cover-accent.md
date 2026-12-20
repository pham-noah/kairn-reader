# ADR 0007 — "Match the cover": the cover supplies the hue, nothing else

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/CoverAccent.kt` → `object CoverAccent`

The accent a book's own cover suggests. "Match the cover" is only worth having if it stays
legible: a cover is a picture, and the honest colour of a picture is usually too dark, too grey
or too pale to sit under a switch and carry text. So the cover supplies the *hue* and nothing
else - `normalise` pins saturation and lightness into the band the five hand-picked accents
occupy, and `inkFor` derives the ink from the result exactly as the fixed palette does by hand.

Sampling reads the thumbnail that the shelf already decoded and cached, so this costs one small
decode per book per process. Books with no artwork borrow the colour their generated cover is
drawn in, which is a real colour of the book as the reader sees it, so those keep working
without a special case at the call site.
