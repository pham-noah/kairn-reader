package app.kairn.ui

import app.kairn.data.Mark

/**
 * The parts of the reader that are arithmetic rather than Android: how long is left, which marks belong to
 * a chapter, and what a list looks like after a delete.
 */
object ReaderLogic {

    /** Saving on every locator would write the disk on every page turn; this is the floor between saves. */
    const val SAVE_INTERVAL_MS = 5_000L

    /** A page turn inside the floor waits this long, so a run of turns costs one write. */
    const val SAVE_DEBOUNCE_MS = 800L

    /** No wait if the floor has passed, otherwise the debounce. */
    fun saveDelay(now: Long, lastSaved: Long): Long =
        if (now - lastSaved >= SAVE_INTERVAL_MS) 0 else SAVE_DEBOUNCE_MS

    /**
     * A table-of-contents entry reduced to what the title map needs. Readium's Link is unusable in a JVM
     * test (Href parses through android.net.Uri), so the walk takes this instead of a Link.
     */
    class TocNode(val href: String, val title: String?, val children: List<TocNode> = emptyList())

    /**
     * href -> chapter title, from the table of contents, so scrubbing can name the chapter. A TOC href
     * carries its folder (OEBPS/ch03.xhtml) while a locator often carries only ch03.xhtml, so key both.
     * The readingOrder is a flat spine: it fills chapters the TOC skipped and never overwrites one.
     */
    fun chapterTitles(toc: List<TocNode>, readingOrder: List<TocNode>): Map<String, String> {
        val map = HashMap<String, String>()
        // Iterative and bounded: a table of contents from an untrusted file can nest deeper than the JVM stack.
        val stack = ArrayDeque<Pair<TocNode, Int>>()
        toc.asReversed().forEach { stack.addLast(it to 1) }
        while (stack.isNotEmpty()) {
            val (l, depth) = stack.removeLast()
            l.title?.takeIf { it.isNotBlank() }?.let { title ->
                val href = l.href.toString()
                map[href] = title
                map[href.substringAfterLast('/')] = title
            }
            if (depth < MAX_TOC_DEPTH) l.children.asReversed().forEach { stack.addLast(it to depth + 1) }
        }
        readingOrder.forEach { l ->
            l.title?.takeIf { it.isNotBlank() }?.let { map.putIfAbsent(l.href.toString(), it) }
        }
        return map
    }

    /** A real contents list is a handful of levels; this is only a wall for a crafted one. */
    private const val MAX_TOC_DEPTH = 64

    /** The reading speed behind the time-left estimate. */
    const val WPM = 240

    /** A chapter under this is front matter, a divider or a plate: its words-per-position is noise. */
    const val MIN_CHAPTER_WORDS = 250

    /** One position cannot describe a ratio: Readium always splits a real chapter into several. */
    const val MIN_CHAPTER_POSITIONS = 2

    /**
     * The guard band for the INTERIM estimate only. Readium counts a position as 1024 units of
     * number of characters the content service returns, so the real words-per-position is far higher than
     */
    const val MIN_WORDS_PER_POSITION = 40f
    const val MAX_WORDS_PER_POSITION = 1200f

    /** What has been measured so far, book-wide: words and the positions they occupy. */
    data class Pace(val words: Long = 0, val positions: Int = 0) {
        val wordsPerPosition: Float?
            get() = if (positions > 0 && words > 0)
                (words.toFloat() / positions).coerceIn(MIN_WORDS_PER_POSITION, MAX_WORDS_PER_POSITION)
            else null

        /** Adds a chapter's measurement; anything that cannot describe the book is ignored. */
        fun add(words: Int, positions: Int): Pace {
            if (words < MIN_CHAPTER_WORDS || positions < MIN_CHAPTER_POSITIONS) return this
            val ratio = words.toFloat() / positions
            if (ratio < MIN_WORDS_PER_POSITION || ratio > MAX_WORDS_PER_POSITION) return this
            return Pace(this.words + words, this.positions + positions)
        }
    }

    /**
     * Whole-book minutes left, at [wpm], from the accumulated [pace].
     * Readium splits a resource into positions of even character size, so positions track length closely;
     * words-per-position for the book turns the remaining positions into remaining words.
     */
    fun minutesLeft(pace: Pace, totalPositions: Int, bookProgression: Float, wpm: Int = WPM): Int? {
        val perPosition = pace.wordsPerPosition ?: return null
        if (totalPositions <= 0 || wpm <= 0) return null
        val remaining = ((1f - bookProgression.coerceIn(0f, 1f)) * totalPositions * perPosition).toInt()
        return remaining / wpm
    }

    /**
     * Exact minutes left from the book's own word count, counted once in the background.
     * No ratio, no extrapolation: remaining words are the book's words times what is left of it.
     */
    fun minutesLeftInBook(bookWords: Int, bookProgression: Float, wpm: Int = WPM): Int? {
        if (bookWords <= 0 || wpm <= 0) return null
        val remaining = ((1f - bookProgression.coerceIn(0f, 1f)) * bookWords).toInt()
        return remaining / wpm
    }

    /** Kept here for the reader's own call sites; the counting itself lives in the data layer. */
    fun countWords(bytes: ByteArray): Int = app.kairn.data.Words.count(bytes)

    /** Minutes left in the chapter on screen: its own word count, times what is left of it. */
    fun minutesLeftInChapter(chapterWords: Int, chapterProgression: Float, wpm: Int = WPM): Int? {
        if (chapterWords <= 0 || wpm <= 0) return null
        val remaining = ((1f - chapterProgression.coerceIn(0f, 1f)) * chapterWords).toInt()
        return remaining / wpm
    }

    /** TTS engines take about 4000 characters per utterance; chunk well under that. */
    const val TTS_CHUNK = 3000

    /** Sentences packed into utterances no longer than [TTS_CHUNK]. Nothing is dropped. */
    fun ttsChunks(text: String): List<String> {
        val clean = text.replace(Regex("[ \t]+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        val sentences = clean.split(Regex("(?<=[.!?\u2026])\\s+|\\n+")).filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (sentence in sentences) {
            var piece = sentence
            while (piece.length > TTS_CHUNK) {                 // one monstrous "sentence"
                if (sb.isNotEmpty()) { out += sb.toString(); sb.clear() }
                out += piece.take(TTS_CHUNK)
                piece = piece.drop(TTS_CHUNK)
            }
            if (sb.length + piece.length + 1 > TTS_CHUNK) { out += sb.toString(); sb.clear() }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(piece)
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }

    /** Where in the chapter to start speaking: the reader's progression, snapped forward to a sentence. */
    fun ttsStartOffset(text: String, progression: Float): Int {
        if (text.isEmpty()) return 0
        val rough = (progression.coerceIn(0f, 1f) * text.length).toInt().coerceIn(0, text.length - 1)
        if (rough == 0) return 0
        val end = Regex("[.!?\\u2026]\\s").find(text, rough)?.range?.last ?: return rough
        return (end + 1).coerceIn(0, text.length - 1)
    }

    /**
     * A chunk to speak, and where it starts in the chapter text, so a spoken word maps back to it.
     * [speaker] is "" for the narrator and a name for a quoted line; a chunk never mixes two speakers.
     */
    data class TtsPiece(val start: Int, val text: String, val speaker: String = "")

    private val sentenceEnd = Regex("[.!?\\u2026][\"')\\]]*\\s+|\\n{1,}")

    /**
     * Like [ttsChunks], but each chunk carries its offset in the ORIGINAL text.
     *
     * With [spans] the chunks also break on a change of speaker. That is what makes a cast audible: one
     * utterance carries one voice, and the engine switches between utterances, never inside one.
     */
    fun ttsPieces(text: String, spans: List<SpeechCast.Span> = emptyList()): List<TtsPiece> {
        if (spans.isEmpty()) return chunk(text, 0, text.length, "")
        // A piece is cut by the speaker, not by the sentence: the boundary that matters to the engine is the
        // one where the voice changes, and a sentence can contain two of those.
        val out = ArrayList<TtsPiece>(spans.size)
        for (s in spans) out += chunk(text, s.start.coerceIn(0, text.length), s.end.coerceIn(0, text.length), s.speaker)
        return out
    }

    /** One speaker's [from]..[to] of [text], packed into utterances no longer than [TTS_CHUNK]. */
    private fun chunk(text: String, from: Int, to: Int, speaker: String): List<TtsPiece> {
        val out = ArrayList<TtsPiece>()
        var cur: StringBuilder? = null
        var curStart = 0
        fun flush() {
            cur?.let { if (it.isNotEmpty()) out += TtsPiece(curStart, it.toString(), speaker) }
            cur = null
        }
        var start = from
        while (start < to) {
            val m = sentenceEnd.find(text, start)
            val end = when {
                m == null -> to
                m.range.last + 1 > to -> to
                else -> m.range.last + 1
            }
            val raw = text.substring(start, end)
            val body = raw.trim()
            start = end
            if (body.isEmpty()) continue
            val lead = start - raw.length + (raw.length - raw.trimStart().length)
            var piece = body
            var at = lead
            while (piece.length > TTS_CHUNK) {
                flush()
                out += TtsPiece(at, piece.take(TTS_CHUNK), speaker)
                piece = piece.drop(TTS_CHUNK); at += TTS_CHUNK
            }
            var c = cur
            if (c == null) { c = StringBuilder(); cur = c; curStart = at }
            else if (c.length + piece.length + 1 > TTS_CHUNK) {
                flush(); c = StringBuilder(); cur = c; curStart = at
            }
            if (c.isNotEmpty()) c.append(' ')
            c.append(piece)
        }
        flush()
        return out
    }

    /** The sentence around [at], as a start/end pair inside [text]. */
    fun sentenceAt(text: String, at: Int): Pair<Int, Int> {
        if (text.isEmpty()) return 0 to 0
        val pos = at.coerceIn(0, text.length - 1)
        val stops = ".!?\u2026\n"
        var s = pos
        while (s > 0 && stops.indexOf(text[s - 1]) < 0) s--
        var e = pos
        while (e < text.length - 1 && stops.indexOf(text[e]) < 0) e++
        e = (e + 1).coerceAtMost(text.length)
        if (e - s > 180) { s = (pos - 60).coerceAtLeast(0); e = (s + 180).coerceAtMost(text.length) }
        return s to e
    }

    /** Marks minus one id. Used by every delete, so the "already gone" case is the same everywhere. */
    fun withoutMark(marks: List<Mark>, id: String): List<Mark> = marks.filterNot { it.id == id }

    /** True when any bookmark in [marks] sits in [href]. One bookmark per chapter is decided by this. */
    fun chapterHasBookmark(marks: List<Mark>, href: String, hrefOf: (Mark) -> String?): Boolean =
        marks.any { it.kind == "bookmark" && hrefOf(it) == href }

    /**
     * Whether a flick at [y] may page the chapter: only on the page itself. The two bars and the toast pill
     * are Compose content in the same window as the book, and the Activity's swipe gate swallows the
     * ACTION_UP when it takes a flick — so a drag that starts on any of them both pages the chapter and
     * starves the control of the gesture. A band whose top is not above its bottom (a bar that is out of
     * composition, a pill that is gone) protects nothing.
     */
    fun flickPagesFrom(y: Float, topBarBottom: Float, bottomBarTop: Float, pillTop: Float, pillBottom: Float): Boolean {
        if (y < topBarBottom || y >= bottomBarTop) return false
        return !(pillBottom > pillTop && y >= pillTop && y <= pillBottom)
    }

    /** A third of the width each side pages, the middle turns the bars; the bands are the same in both modes. */
    const val TAP_EDGE = 0.30f
    const val TAP_END = 0.70f

    /** What a tap on the page means. */
    enum class TapAction { BACK, FORWARD, CHROME }

    /**
     * Which page a tap falls on, from where it landed.
     *
     * The rule was written out twice in the reader's tap listener - once for scroll mode and once for paging -
     * and neither copy had a test, so the split, the boundaries and the RTL mirror were only ever checked by
     * hand on a phone. It is arithmetic, so it lives here and runs on the JVM.
     *
     * Scroll mode has no pages: the middle is the only zone that exists while the chapter actually scrolls.
     * A chapter too short to scroll keeps its edges live, because a tap that can only raise the bars is a dead
     * page. A boundary belongs to the middle - a tap exactly at 30% is not the edge.
     */
    fun tapAction(x: Float, width: Float, rtl: Boolean, scrolling: Boolean, canScroll: Boolean): TapAction {
        if (width <= 0f) return TapAction.CHROME      // no layout yet: nowhere is an edge
        if (scrolling && canScroll) return TapAction.CHROME
        return when {
            x < width * TAP_EDGE -> if (rtl) TapAction.FORWARD else TapAction.BACK
            x > width * TAP_END -> if (rtl) TapAction.BACK else TapAction.FORWARD
            else -> TapAction.CHROME
        }
    }

    /** Which page a volume key turns, or none. */
    enum class VolumeTurn { BACK, FORWARD, NONE }

    /**
     * R-07's other hand: the volume rocker turns the page, unless the reader switched it off or a sheet is up.
     *
     * The sheet half is the point. The search field and the note editor live in the reader's own window, so
     * without this a volume key pressed while typing a note would turn the page under the keyboard. Both keys
     * are also swallowed on the way up, or the system would change a call volume after the app took the press.
     */
    fun volumeTurn(up: Boolean, down: Boolean, enabled: Boolean, sheetOpen: Boolean): VolumeTurn = when {
        !enabled || sheetOpen -> VolumeTurn.NONE
        up -> VolumeTurn.BACK
        down -> VolumeTurn.FORWARD
        else -> VolumeTurn.NONE
    }

    /**
     * What the seek bar shows while a thumb is on it, and just after it lets go.
     *
     * Releasing used to drop the dragged value immediately and fall back to `bookProgress`, which is only written
     * when the *new* locator arrives - so every seek snapped the knob back to where it started and then jumped
     * forward a moment later, once per drag. The release value is held until progress moves off the value it had
     * when the thumb went down, or until the caller's timeout, whichever comes first. A release at the value the
     * book already has is not held at all: the reader will not write a new locator for a seek to where it already
     * is, so there is nothing to wait for.
     */
    fun seekValue(dragging: Float?, released: Float?, progress: Float): Float = dragging ?: released ?: progress

    /** True while a released seek is still waiting for the reader to land: no new locator has been written yet. */
    fun seekHeld(released: Float?, base: Float, progress: Float): Boolean =
        released != null && released != base && progress == base

    /**
     * Last path segment with any fragment dropped. A TOC href is relative to its own entry ("ch03.xhtml")
     * while a locator href is not ("OEBPS/ch03.xhtml"), so the two never compare equal as strings.
     */
    fun chapterKey(href: String?): String? =
        href?.substringBefore('#')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

    /**
     * Whether a figure for "this chapter" can describe the position the bar is showing. It can when the bar is
     * not showing a position at all, and when that position is in the chapter on screen; it cannot when a thumb
     * has carried the bar into another chapter, because the word count and the progress held are that one's.
     */
    fun chapterFigureApplies(previewHref: String?, hereHref: String?): Boolean =
        previewHref == null || (chapterKey(hereHref) != null && chapterKey(previewHref) == chapterKey(hereHref))
}
