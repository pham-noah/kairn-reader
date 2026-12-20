# ADR 0008 — Reading presets describe the sliders; they do not own them

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `data/ReadingPresets.kt` → `enum class ReadingPreset`

Three ways a page can look, written as values rather than described in a sentence. Readers were
being asked to tune five sliders - size, leading, paragraph gap, margins, and then to judge the
result on a page they had to leave Settings to see. These are the three answers people actually
give ("smaller", "normal", "bigger than that"), and each one moves the four numbers that make
the answer true.

`of` runs backwards so the tiles can show which preset a reader is currently on, and so that
nudging any of the four sliders by hand simply stops any tile being selected - the presets
describe the sliders, they do not own them.
