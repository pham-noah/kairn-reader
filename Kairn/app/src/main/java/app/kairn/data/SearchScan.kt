package app.kairn.data

import org.json.JSONArray

/**
 * The substring scan behind search, over chapters that are already parsed.
 *
 * Pure on purpose: no Android context, no disk, no Readium. It takes a dump's chapters and answers with
 * hits, so the same function runs in the app and in a host-JVM harness.
 */
object SearchScan {

    /** One hit: where it is, what matched, and the line to show for it. */
    class Hit(val href: String, val title: String, val progression: Double, val snippet: String)

    /** Case-insensitive substring search over one book's dump, at most [perBook] hits. */
    fun scan(chapters: JSONArray, query: String, perBook: Int): List<Hit> {
        val q = query.trim()
        val out = ArrayList<Hit>()
        for (i in 0 until chapters.length()) {
            if (out.size >= perBook) break
            val c = chapters.optJSONObject(i) ?: continue
            val text = c.optString("text")
            if (text.isEmpty()) continue
            var at = text.indexOf(q, ignoreCase = true)
            while (at >= 0 && out.size < perBook) {
                val before = text.substring(maxOf(0, at - 30), at).trimStart()
                val after = text.substring(minOf(text.length, at + q.length), minOf(text.length, at + q.length + 80)).trimEnd()
                out += Hit(
                    href = c.optString("href"),
                    title = c.optString("title"),
                    // Progression is approximate: a hit only has to open near the match.
                    progression = if (text.isEmpty()) 0.0 else at.toDouble() / text.length,
                    snippet = listOf(before, text.substring(at, minOf(text.length, at + q.length)), after).filter { it.isNotBlank() }.joinToString(" "),
                )
                at = text.indexOf(q, at + q.length, ignoreCase = true)
            }
        }
        return out
    }
}
