package app.kairn.data

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Stable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Plain JSON on disk (DEC-8).
 * Every write goes to a temp file and is renamed over the original, so a crash or power loss mid-write can never leave a half-written file.
 * WRITE PATH (off the main thread).
 */
@Stable
class Store private constructor(val root: File, val copiesDir: File) {
    /** Production: the app's private files dir. */
    constructor(ctx: Context) : this(File(ctx.filesDir, "data"), File(ctx.filesDir, "imported"))

    val booksDir = File(root, "books").apply { mkdirs() }
    val coversDir = File(root, "covers").apply { mkdirs() }
    val thumbsDir = File(root, "thumbs").apply { mkdirs() }     // small pre-decoded cover thumbnails
    val posDir = File(root, "pos").apply { mkdirs() }           // the reading position, apart from the marks
    val castDir = File(root, "cast").apply { mkdirs() }         // one cast per book: who speaks in which voice
    private val settingsFile = File(root, "settings.json")
    private val statsFile = File(root, "stats.json")

    init { copiesDir.mkdirs() }        // a constructor param, so nothing else creates it

    /**
     * True when [file] is a copy this app made: inside [copiesDir] or a subfolder of it (Wi-Fi uploads land in
     * `copiesDir/wifi/`). Compared on canonical paths, so `imported/../` cannot pass. One rule for the three
     * places that need it - remove, backup and relink - because three private versions of it is how the Wi-Fi
     * copies ended up neither backed up nor deleted.
     */
    fun isOwnCopy(file: File): Boolean = runCatching {
        val root = copiesDir.canonicalFile
        val f = file.canonicalFile
        f != root && f.path.startsWith(root.path + File.separator)
    }.getOrDefault(false)


    val books = MutableStateFlow<List<Book>>(emptyList())
    val settings = MutableStateFlow(AppSettings())
    /** DS-02: minutes read per day. Kept out of settings.json so an old record never fights a new one. */
    val stats = MutableStateFlow(ReadingStats())

    // ---- serial, coalescing writer. Declared before init, which calls reload() -> flush(). ----
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "kairn-store") }
    private val lock = Any()
    private val pending = LinkedHashMap<File, () -> Unit>()     // newest job per file wins
    private var draining = false                                 // guarded by [lock]

    private fun enqueue(key: File, job: () -> Unit) {
        synchronized(lock) {
            pending[key] = job
            if (draining) return                                 // the running drain will pick it up
            draining = true
            // Submitted INSIDE the lock: flush() reads `draining` under the same lock, so a submit outside
            // it could let a flush return while the write was still pending - which is what a backup zips.
            io.execute(::drain)
        }
    }

    private fun drain() {
        while (true) {
            val job = synchronized(lock) {
                val iter = pending.entries.iterator()
                if (iter.hasNext()) { val e = iter.next(); iter.remove(); e.value }
                else { draining = false; null }
            } ?: return
            // A failed write (disk full, ...) must not kill the writer; the in-memory state stays valid.
            runCatching(job).onFailure { Log.w("KairnStore", "write failed", it) }
        }
    }

    /**
     * Writes a whole file through the SAME serial writer as every other write, so a restore cannot be
     * overtaken by a still-queued snapshot for that file. [reload] flushes, so a caller that reloads
     * straight after is still ordered correctly.
     */
    fun writeFile(target: File, text: String) = enqueue(target) { writeAtomic(target, text) }

    /**
     * Blocks until every write queued BEFORE this call is on disk. Cheap no-op when idle.
     * Blocking: call from a background thread only (Backup already runs on Dispatchers.IO).
     */
    fun flush() {
        if (synchronized(lock) { draining }) io.submit(Runnable {}).get()
    }

    private val loadedOnce = kotlinx.coroutines.CompletableDeferred<Unit>()
    private val loadedFlow = MutableStateFlow(false)

    /** True once the first [load] has finished. Plain read; use [loaded] from a composable. */
    val isLoaded: Boolean get() = loadedOnce.isCompleted

    /**
     * [isLoaded] as a StateFlow, for screens that draw a placeholder until the first read finishes.
     * An EMPTY library emits nothing on [books], so a plain boolean read in composition would leave the
     * library stuck on its "loading" layout forever on a first run - the read finishing is itself an event.
     */
    val loaded: StateFlow<Boolean> = loadedFlow

    /** The first read of the library from disk, off the main thread. */
    suspend fun load() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { reload() }        // a failure must not leave every caller waiting forever
        loadedOnce.complete(Unit)
        loadedFlow.value = true
    }

    /**
     * Suspends until the first [load] finishes. A cold write without it would act on an EMPTY library:
     * addBook would not find the existing record and would `put` a fresh one over it, losing that book's
     * marks and reading position, and a scan would re-add what is already known.
     */
    suspend fun awaitLoaded() = loadedOnce.await()

    /** Re-reads everything from disk. Flushes first so queued writes are not lost or overwritten. */
    @Synchronized
    fun reload() {
        flush()
        // Parsed in parallel: a large library is hundreds of small JSON files, and this is the cold start.
        books.value = booksDir.listFiles { f -> f.extension == "json" }.orEmpty().toList()
            .parallelStream()
            .map { f -> runCatching { Book.from(JSONObject(f.readText())) }.getOrNull() }
            .filter { it != null }
            .map { withPosition(it!!) }
            .collect(java.util.stream.Collectors.toList())
        // A settings file that will not parse must not cost the reader their theme, folders and onboarding
        // state: keep the previous values, keep a copy of the broken file, and salvage what can be salvaged.
        readSettings()?.let { settings.value = it }

        // Reading stats are a separate file and a separate flow: a broken stats.json must not cost the
        // reader their library, their positions or their settings.
        runCatching { ReadingStats.from(JSONObject(statsFile.readText())) }
            .onSuccess { stats.value = it }
            .onFailure { if (statsFile.exists()) Log.w("KairnStore", "stats.json could not be read; keeping the current record", it) }
    }

    fun get(id: String) = books.value.firstOrNull { it.id == id }


    /**
     * Reads settings.json. On a parse failure the file is copied to settings.json.bak (so nothing is lost when
     * the next save overwrites it) and the keys are dropped one at a time until the rest parses: one bad value
     * costs that one setting, not all of them.
     */
    private fun readSettings(): AppSettings? {
        if (!settingsFile.exists()) return null
        val text = runCatching { settingsFile.readText() }.getOrNull() ?: return null
        runCatching { AppSettings.from(JSONObject(text)) }.onSuccess { return it }
        runCatching { settingsFile.copyTo(File(root, "settings.json.bak"), overwrite = true) }
        val o = runCatching { JSONObject(text) }.getOrNull()
            ?: return null.also { Log.w("KairnStore", "settings.json is not JSON; kept as settings.json.bak") }
        // Greedy: drop one key at a time until the rest parses. Terminates because every pass removes one.
        val dropped = mutableListOf<String>()
        while (true) {
            val parsed = runCatching { AppSettings.from(o) }.getOrNull()
            if (parsed != null) {
                if (dropped.isNotEmpty()) Log.w("KairnStore", "settings.json: dropped ${dropped.joinToString()}")
                return parsed
            }
            val k = o.keys().asSequence().firstOrNull() ?: break
            o.remove(k); dropped += k
        }
        Log.w("KairnStore", "settings.json could not be salvaged; kept as settings.json.bak")
        return null
    }

    /** Lookup by location. Used on scan so an unchanged file costs no hashing. */
    fun findByUri(uri: String) = books.value.firstOrNull { it.uri == uri }

    fun coverFile(id: String) = File(coversDir, "$id.jpg")

    /** Small pre-scaled cover used by the Library grid. Decoding this is cheap; the full cover is not. */
    fun thumbFile(id: String) = File(thumbsDir, "$id.jpg")

    /** Where this book's position lives: a few hundred bytes, so a page turn does not rewrite its marks. */
    fun posFile(id: String) = File(posDir, "$id.json")

    /** The cast this reader gave this book (BookCast). Its own folder so a backup carries it by name. */
    fun castFile(id: String) = File(castDir, "$id.json")

    /** Never throws: a cast file that will not parse is a book that reads in one voice, not a broken app. */
    fun loadCast(id: String): BookCast {
        if (!Book.isSafeId(id)) return BookCast()
        val f = castFile(id)
        if (!f.exists()) return BookCast()
        return runCatching { BookCast.from(JSONObject(f.readText())) }.getOrDefault(BookCast())
    }

    fun saveCast(id: String, cast: BookCast) {
        if (!Book.isSafeId(id)) return
        val f = castFile(id)
        writeFile(f, cast.toJson().toString())
    }

    /**
     * R-09. The position, progress, last read and status move to the sidecar and the record keeps everything
     * else, so saving a page does not serialise every mark in the book. Memory is the same Book as before;
     * only the disk write is smaller.
     */
    @Synchronized
    fun savePosition(id: String, f: (Book) -> Book) {
        val old = get(id) ?: return
        val b = f(old)
        if (b == old) return
        val json = JSONObject()
            .put("locator", b.locator ?: JSONObject.NULL)
            .put("progress", b.progress.toDouble())
            .put("lastRead", b.lastRead)
            .put("status", b.status.name)
        val file = posFile(id)
        enqueue(file) { writeAtomic(file, json.toString()) }
        // Order is kept: a page turn must not move a book to the end of the library.
        books.update { list -> list.map { if (it.id == id) b else it } }
    }

    /** The sidecar laid over its record. A missing or unreadable one leaves the record as it is. */
    private fun withPosition(b: Book): Book {
        val file = posFile(b.id)
        if (!file.exists()) return b
        val o = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return b
        return b.copy(
            locator = o.optString("locator").takeIf { it.isNotEmpty() && it != "null" } ?: b.locator,
            progress = o.optDouble("progress", b.progress.toDouble()).toFloat(),
            lastRead = o.optLong("lastRead", b.lastRead),
            status = runCatching { Status.valueOf(o.getString("status")) }.getOrDefault(b.status),
        )
    }

    @Synchronized
    fun put(b: Book) {
        if (!Book.isSafeId(b.id)) { Log.w("KairnStore", "refusing a record whose id is not a file name"); return }
        if (get(b.id) == b) return                               // identical record: nothing to write or emit
        val file = File(booksDir, "${b.id}.json")
        enqueue(file) { writeAtomic(file, b.toJson().toString(2)) }
        books.update { list -> list.filterNot { it.id == b.id } + b }
    }

    /**
     * Read-modify-write, ATOMIC: @Synchronized so a position save (reader) and a mark added at the same
     * moment cannot both start from the same old Book and drop one of the changes.
     */
    @Synchronized
    fun update(id: String, f: (Book) -> Book) { get(id)?.let { put(f(it)) } }

    /**
     * Something that keeps per-book files of its own and has to drop them when the book leaves the library -
     * the search dump and the positions cache, today.
     */
    fun interface RemovalListener {
        fun onRemoved(bookId: String)
    }

    private val removalListeners = mutableListOf<RemovalListener>()

    /**
     * Registers a listener that must be told when a book leaves the library. A list rather than one nullable
     * field, because a single slot that was assigned once from KairnApp could be left unwired - and then a
     * removed book's dump stayed on disk with nothing to say so.
     */
    fun onBookRemoved(listener: RemovalListener) {
        synchronized(removalListeners) { removalListeners += listener }
    }

    @Synchronized
    fun remove(id: String) {
        // Ids become file names a few lines down: one that is not ours must never reach the delete.
        if (!Book.isSafeId(id)) return
        // The EPUB is part of the book, but it lives outside data/. Read the uri before the record goes, and
        // delete the copy only when it is one this app made: a record pointing at the user's own file must
        // never take that file with it.
        val copy = books.value.firstOrNull { it.id == id }?.uri
            ?.let { runCatching { java.net.URI(it) }.getOrNull() }
            ?.takeIf { it.scheme == "file" && it.path != null }
            ?.let { File(it.path) }
            ?.takeIf { isOwnCopy(it) }
        // Before the records go: a listener that needs the old record can still read it.
        synchronized(removalListeners) { removalListeners.toList() }.forEach { it.onRemoved(id) }
        books.update { l -> l.filterNot { it.id == id } }
        // Queued like writes, so a pending older write for the same file cannot bring it back.
        for (f in listOf(File(booksDir, "$id.json"), posFile(id), coverFile(id), thumbFile(id), castFile(id))) enqueue(f) { f.delete() }
        copy?.let { c -> enqueue(c) { c.delete() } }
    }

    /**
     * R-10 keeps the reading settings per book, and they stay per book: this is the reader saying so from the
     * other end - one book, then every book. Each record goes through the same coalescing queue as a single
     * set, so the library does not turn into a burst of writes.
     */
    @Synchronized
    fun applyPrefsToAll(p: ReaderPrefs) {
        for (b in books.value) if (b.prefs != p) update(b.id) { it.copy(prefs = p) }
    }

    @Synchronized
    fun saveSettings(f: (AppSettings) -> AppSettings) {
        val s = f(settings.value)
        if (s == settings.value) return                          // unchanged: no serialise, no write (as put() does)
        enqueue(settingsFile) { writeAtomic(settingsFile, s.toJson().toString(2)) }
        settings.value = s
    }

    /**
     * DS-02. Same coalescing writer as everything else: closing the reader three times in a row costs one
     * write, and a session record cannot be overtaken by a restore.
     */
    @Synchronized
    fun saveStats(f: (ReadingStats) -> ReadingStats) {
        val s = f(stats.value)
        if (s == stats.value) return
        enqueue(statsFile) { writeAtomic(statsFile, s.toJson().toString(2)) }
        stats.value = s
    }

    companion object {
        /** Tests: everything under one temp directory instead of a Context's filesDir. */
        fun forTesting(baseDir: File) = Store(File(baseDir, "data"), File(baseDir, "imported"))

        fun writeAtomic(target: File, text: String) {
            // Never throws: a write that cannot land leaves the previous file intact and the caller keeps
            // going, even when something occupies the temporary file's path.
            runCatching {
                val tmp = File(target.parentFile, target.name + ".tmp")
                // Synced before the rename: the move is atomic against a crash, but the bytes are still in the
                // page cache, and a power cut can leave a correctly-named file full of zeros. Cheap - these are
                // kilobyte records - and it is the difference between "atomic" and "atomic and durable".
                java.io.FileOutputStream(tmp).use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                    out.flush()
                    out.fd.sync()
                }
                // ATOMIC_MOVE replaces the target in one step: the old record is never truncated before the
                // new one is complete, and a write that cannot land leaves the previous file untouched.
                val moved = runCatching {
                    java.nio.file.Files.move(
                        tmp.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    )
                }.isSuccess || tmp.renameTo(target)
                if (!moved) Log.w("KairnStore", "could not replace ${target.name}; the previous file is intact")
            }.onFailure { Log.w("KairnStore", "could not write ${target.name}", it) }
        }
    }
}
