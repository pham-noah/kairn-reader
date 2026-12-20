package app.kairn.data

import kotlin.math.abs

/** See `docs/adr/0008-reading-presets.md`. */
enum class ReadingPreset(
    val fontScale: Double,
    val lineHeight: Double,
    val paragraphSpacing: Double,
    val margins: Double,
) {
    COMPACT(0.88, 1.34, 0.30, 1.45),
    COMFORTABLE(1.0, 1.5, 0.5, 1.0),
    LARGE(1.34, 1.78, 0.85, 0.66),
    ;

    /** The prefs with this preset's four numbers in place; everything else the reader chose is left alone. */
    fun appliedTo(p: ReaderPrefs): ReaderPrefs =
        p.copy(fontScale = fontScale, lineHeight = lineHeight, paragraphSpacing = paragraphSpacing, margins = margins)

    companion object {
        /** Which preset these numbers are, or null once a slider has been moved to something that is not one. */
        fun of(p: ReaderPrefs): ReadingPreset? = entries.firstOrNull {
            abs(p.fontScale - it.fontScale) < 0.02 && abs(p.lineHeight - it.lineHeight) < 0.02 &&
                abs(p.paragraphSpacing - it.paragraphSpacing) < 0.02 && abs(p.margins - it.margins) < 0.02
        }
    }
}
