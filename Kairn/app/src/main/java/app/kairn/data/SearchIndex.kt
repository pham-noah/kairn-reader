package app.kairn.data

import androidx.core.net.toUri

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Locator.Locations
import org.readium.r2.shared.publication.Locator.Text
import org.readium.r2.shared.publication.services.content.content
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * One gzipped text dump per book (`filesDir/search/<id>.json.gz`), so a repeat search greps disk instead of
 * re-parsing every EPUB. Hits keep a real href and progression, so tapping one opens the right chapter.
 * Invalidated by the book file's size and mtime; "Clear cache" in Settings drops the lot.
 */
class SearchIndex(private val ctx: Context, private val store: Store, private val readium: ReadiumHelper) {

    private val dir = File(ctx.filesDir, "search")

    private class Parsed(val stamp: Pair<Long, Long>, val chapters: JSONArray, val bytes: Int)

    private val parsedCache: MutableMap<String, Parsed> = object : LinkedHashMap<String, Parsed>(16, 0.75f, true) {}
    private val parsedBytes = java.util.concurrent.atomic.AtomicInteger(0)
    private val parsedLock = Any()

    private fun rememberParsed(id: String, parsed: Parsed?) = synchronized(parsedLock) {
        if (parsed == null) {
            parsedCache.remove(id)?.let { parsedBytes.addAndGet(-it.bytes) }
            return
        }
        parsedCache.put(id, parsed)?.let { parsedBytes.addAndGet(-it.bytes) }
        parsedBytes.addAndGet(parsed.bytes)
        while (parsedCache.size > 8 || parsedBytes.get() > 32 * 1024 * 1024) {
            val eldest = parsedCache.keys.firstOrNull() ?: break
            if (eldest == id) break
            val gone = parsedCache.remove(eldest) ?: break
            parsedBytes.addAndGet(-gone.bytes)
        }
    }

    private fun cachedParsed(id: String): Parsed? = synchronized(parsedLock) { parsedCache[id] }

    private val memChapters = java.util.concurrent.ConcurrentHashMap<String, JSONArray>()
    private fun memChapters(id: String): JSONArray? = memChapters[id]

    fun putChapters(id: String, chapters: JSONArray) {
        memChapters[id] = chapters
    }

    fun chaptersArray(chapters: List<Chapter>): JSONArray =
        JSONArray(chapters.map { JSONObject().put("href", it.href).put("title", it.title).put("text", it.text) })

    suspend fun extract(book: Book, pub: org.readium.r2.shared.publication.Publication): List<Chapter> {
        val out = ArrayList<Chapter>()
        var budget = MAX_CHARS
        for (item in pub.readingOrder.take(MAX_CHAPTERS)) {
            if (budget <= 0) break
            val hrefUrl = Url(item.href.toString()) ?: continue
            val loc = Locator(hrefUrl, item.mediaType ?: MediaType.XHTML, null, Locations(), Text())
            val text = runCatching { pub.content(loc)?.text() }.getOrNull() ?: continue
            if (text.isBlank()) continue
            val trimmed = text.take(budget)
            budget -= trimmed.length
            val title = runCatching { pub.tableOfContents.find { it.href.toString() == item.href.toString() }?.title }.getOrNull()
            out += Chapter(item.href.toString(), title ?: item.href.toString().substringAfterLast('/'), trimmed)
        }
        return out
    }

    data class Chapter(val href: String, val title: String, val text: String)

    /** A hit from the cache: enough to show it and to open the book there. */
    data class Cached(val href: String, val title: String, val progression: Double, val snippet: String)

    private fun fileFor(id: String) = File(dir, "$id.json.gz")

    private fun stamp(book: Book): Pair<Long, Long>? {
        // DocumentFile cannot stat a file:// book (it speaks DocumentsContract), so stat the copy directly.
        if (book.uri.startsWith("file:")) {
            val f = book.uri.toUri().path?.let(::File) ?: return null
            return if (f.exists()) f.length() to f.lastModified() else null
        }
        val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(ctx, book.uri.toUri()) ?: return null
        if (!doc.exists()) return null
        return doc.length() to doc.lastModified()
    }

    /** True when this book has a usable dump for the file it currently points at. */
    fun isFresh(book: Book): Boolean = open(book) != null

    /**
     * The dump's chapters when it still describes the file the book points at, else null. One inflate and one
     * parse: freshness and the scan used to read the same multi-MB file two or three times per query.
     */
    fun open(book: Book): JSONArray? {
        val f = fileFor(book.id)
        if (!f.exists() || f.length() == 0L) return null
        val (size, mtime) = stamp(book) ?: return null
        cachedParsed(book.id)?.let { if (it.stamp == (size to mtime)) return it.chapters }
        if (memChapters(book.id) != null) return memChapters(book.id)
        val inflated = runCatching { readDump(f) }.getOrNull() ?: return null
        val root = runCatching { JSONObject(String(inflated)) }.getOrNull() ?: return null
        val meta = root.optJSONObject("meta") ?: return null
        if (meta.optLong("size") != size || meta.optLong("mtime") != mtime) return null
        val chapters = root.optJSONArray("chapters") ?: return null
        rememberParsed(book.id, Parsed(size to mtime, chapters, inflated.size))
        return chapters
    }


    suspend fun buildFromMemory(book: Book): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val (size, mtime) = stamp(book) ?: return@runCatching false
            val arr = memChapters(book.id) ?: return@runCatching false
            if (arr.length() == 0) return@runCatching false
            val root = JSONObject()
                .put("meta", JSONObject().put("size", size).put("mtime", mtime).put("v", 1))
                .put("chapters", arr)
            val target = fileFor(book.id)
            val tmp = File(dir, target.name + ".tmp")
            val bytes = root.toString().toByteArray()
            GZIPOutputStream(tmp.outputStream().buffered()).use { it.write(bytes) }
            val moved = runCatching {
                java.nio.file.Files.move(tmp.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            }.isSuccess || tmp.renameTo(target)
            if (!moved) { tmp.delete(); return@runCatching false }
            rememberParsed(book.id, Parsed(size to mtime, arr, bytes.size))
            true
        }.getOrDefault(false)
    }

    /** Reads a book once and writes its dump. Returns false when the book could not be read at all. */
    suspend fun build(book: Book): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val (size, mtime) = stamp(book) ?: return@runCatching false
            val pub = readium.open(book.uri.toUri()) ?: return@runCatching false
            try {
                val chapters = extract(book, pub)
                if (chapters.isEmpty()) return@runCatching false
                val root = JSONObject()
                    .put("meta", JSONObject().put("size", size).put("mtime", mtime).put("v", 1))
                    .put("chapters", chaptersArray(chapters))
                // Written beside itself and renamed, the way PositionsCache does it: a kill in the middle of a
                // book's dump used to leave a gzip that only failed when that book was next searched.
                val target = fileFor(book.id)
                val tmp = File(dir, target.name + ".tmp")
                val bytes = root.toString().toByteArray()
                GZIPOutputStream(tmp.outputStream().buffered()).use { it.write(bytes) }
                val moved = runCatching {
                    java.nio.file.Files.move(tmp.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE)
                }.isSuccess || tmp.renameTo(target)
                if (!moved) { tmp.delete(); return@runCatching false }
                rememberParsed(book.id, Parsed(size to mtime,
                    root.optJSONArray("chapters") ?: org.json.JSONArray(), bytes.size))
                true
            } finally {
                pub.close()
            }
        }.getOrDefault(false)
    }

    /** Case-insensitive substring search over one book's dump. */
    suspend fun search(book: Book, query: String, perBook: Int): List<Cached> = withContext(Dispatchers.IO) {
        searchIn(open(book) ?: return@withContext emptyList(), query, perBook)
    }

    /**
     * The scan itself, over chapters that are already parsed. The loop lives in [SearchScan], which is
     * pure - no context, no disk, no Readium - so a host-JVM harness measures the same code the app runs.
     */
    fun searchIn(chapters: JSONArray, query: String, perBook: Int): List<Cached> =
        SearchScan.scan(chapters, query, perBook).map { Cached(it.href, it.title, it.progression, it.snippet) }

    /** Which books have a dump. Settings counts them together with the positions cache, without double-counting. */
    fun ids(): Set<String> = dir.listFiles().orEmpty().map { it.name.removeSuffix(".json.gz") }.toSet()

    /** The number of books with a dump, and how much disk they use - shown in Settings. */
    fun stats(): Pair<Int, Long> = dir.listFiles().orEmpty().let { files -> files.size to files.sumOf { it.length() } }

    /** A book left the library: its dump must not outlive it. */
    fun forget(id: String) {
        memChapters.remove(id)
        rememberParsed(id, null)
        runCatching { fileFor(id).delete() }
    }

    /** Drops dumps for books that are no longer in the library (a delete that raced, or a crash). */
    fun prune(known: Set<String>) {
        memChapters.keys.filter { it !in known }.forEach { memChapters.remove(it) }
        synchronized(parsedLock) { parsedCache.keys.filter { it !in known }.forEach { rememberParsed(it, null) } }
        dir.listFiles().orEmpty().forEach { f ->
            val id = f.name.removeSuffix(".json.gz")
            if (id !in known) runCatching { f.delete() }
        }
    }

    fun clear() {
        memChapters.clear()
        synchronized(parsedLock) {
            parsedCache.clear()
            parsedBytes.set(0)
        }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        dir.delete()
    }

    private fun readDump(f: File): ByteArray = GZIPInputStream(f.inputStream().buffered()).use { it.readBytes() }

    /** Locator for a cached hit, so the reader can open straight at it. */
    fun locator(hit: Cached): Locator? = runCatching {
        val href = Url(hit.href) ?: return null
        Locator(href, MediaType.XHTML, hit.title, Locations(progression = hit.progression), Text())
    }.getOrNull()

    private companion object {
        const val MAX_CHAPTERS = 400
        const val MAX_CHARS = 4_000_000        // ~4 MB of text; a book past this is searched live instead
    }
}
