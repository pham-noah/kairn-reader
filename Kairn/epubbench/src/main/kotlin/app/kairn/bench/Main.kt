package app.kairn.bench

import app.kairn.data.EpubOpf
import app.kairn.data.SearchScan
import app.kairn.data.Words
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Host-JVM harness for Kairn's EPUB path. Three phases, each the shape of real work the app does:
 *
 *  - `import`: what `Library.addBook` runs per book - `EpubOpf.read` (zip walk, container.xml, OPF,
 *    `EpubMeta.parse`) then `Words.count` over every reading-order resource's raw bytes.
 *  - `index`: the search dump `SearchIndex.build` writes - chapter text into JSON, gzip, atomic write.
 *  - `search`: what one library-wide query costs per book - inflate the dump, parse it, then
 *    `SearchScan.scan` over its chapters.
 *
 * The functions under measurement are the app's own, compiled from
 * `Kairn/app/src/main/java/app/kairn/data` by the `syncShipped` task. Readium's own content extraction
 * cannot run here (it needs an Android Context), so the chapter text the dump holds is produced by
 * [extractText]: a plain-JVM stand-in doing the same job (parse the XHTML, collect its text nodes). It
 * only supplies realistic input for the code that IS measured - it is harness scaffolding, not app code.
 *
 * Usage: epubbench [all|import|index|search] [booksDir] [iters]
 */
fun main(args: Array<String>) {
    val mode = args.getOrNull(0) ?: "all"
    val dir = File(args.getOrNull(1) ?: System.getenv("EPUB_BENCH_DIR") ?: "books")
    val iters = (args.getOrNull(2) ?: System.getenv("EPUB_BENCH_ITERS") ?: "1").toInt()
    val books = dir.listFiles().orEmpty().filter { it.name.endsWith(".epub") }.sortedBy { it.name }
    require(books.isNotEmpty()) { "no .epub in ${dir.absolutePath}" }
    println("epubbench mode=$mode books=${books.size} iters=$iters")
    books.forEach { println("  ${it.name} ${it.length()} bytes") }

    val dumps = File(System.getProperty("java.io.tmpdir"), "epubbench-dumps").apply { mkdirs() }
    val queries = listOf("whale", "marriage", "the war")

    var words = 0
    var metas = 0
    var hits = 0
    var chapters = 0

    if (mode == "all" || mode == "import") {
        elapsed("import") {
            repeat(iters) {
                for (b in books) {
                    if (EpubOpf.read { FileInputStream(b) } != null) metas++
                    words = countWords(b)
                }
            }
        }
    }
    if (mode == "words") {
        // Exactly what the Rust bench reads: either every chapter's raw bytes, or the very calls
        // fast-anything recorded (EPUB_BENCH_RECORDINGS), counted in place - no copy inside the timed
        // region, so this is the function's own cost.
        val rec = System.getenv("EPUB_BENCH_RECORDINGS")
        val chapters: List<ByteArray> = if (rec != null) {
            File(rec).readLines().filter { it.isNotBlank() }.map { line ->
                val arr = JSONObject(line).getJSONArray("args").getJSONArray(0)
                ByteArray(arr.length()) { arr.getInt(it).toByte() }
            }
        } else {
            books.flatMap { b ->
                ZipFile(b).use { zip -> chapterNames(zip).map { name -> read(zip, name) } }
            }
        }
        println("words chapters=${chapters.size} bytes=${chapters.sumOf { it.size }}")
        var sink = 0L
        for (c in chapters) sink += Words.count(c)
        for (rep in 0..2) {
            val t0 = System.nanoTime()
            var words = 0L
            for (c in chapters) words += Words.count(c)
            val dt = System.nanoTime() - t0
            println(
                "  kotlin rep=$rep words=$words total=${dt / 1000}us " +
                    "percall=%.3fus".format(dt / 1000.0 / chapters.size),
            )
            sink += words
        }
        println("sink=$sink")
    }
    if (mode == "all" || mode == "index") {
        elapsed("index") {
            repeat(iters) { for (b in books) chapters = buildDump(b, dumps) }
        }
    }
    if (mode == "all" || mode == "search") {
        elapsed("search") {
            repeat(iters) { hits = searchAll(books, dumps, queries) }
        }
    }
    println("result words=$words metas=$metas chapters=$chapters hits=$hits")
}

private fun elapsed(label: String, block: () -> Unit) {
    val t0 = System.nanoTime()
    block()
    println("  $label ${(System.nanoTime() - t0) / 1_000_000}ms")
}

/** Every reading-order-ish resource: the XHTML entries, minus the nav document. */
private fun chapterNames(zip: ZipFile): List<String> =
    zip.entries().asSequence()
        .filter { !it.isDirectory }
        .map { it.name }
        .filter { n -> n.endsWith(".xhtml") || n.endsWith(".html") || n.endsWith(".htm") }
        .filterNot { it.substringAfterLast('/').startsWith("nav.") }
        .toList()

private fun read(zip: ZipFile, name: String): ByteArray =
    zip.getInputStream(zip.getEntry(name)).use { it.readBytes() }

/** `ReadiumHelper.countWords`, with the zip standing in for Readium's resource container. */
private fun countWords(book: File): Int {
    var total = 0
    ZipFile(book).use { zip ->
        for (name in chapterNames(zip)) total += Words.count(read(zip, name))
    }
    return total
}

/** `SearchIndex.build`, with [extractText] standing in for Readium's content iterator. */
private fun buildDump(book: File, dumps: File): Int {
    var written = 0
    ZipFile(book).use { zip ->
        val chapters = JSONArray()
        var budget = 4_000_000
        for (name in chapterNames(zip)) {
            if (budget <= 0) break
            val text = extractText(read(zip, name))
            if (text.isBlank()) continue
            val trimmed = text.take(budget)
            budget -= trimmed.length
            chapters.put(
                JSONObject()
                    .put("href", name)
                    .put("title", name.substringAfterLast('/'))
                    .put("text", trimmed),
            )
            written++
        }
        val root = JSONObject()
            .put("meta", JSONObject().put("size", book.length()).put("mtime", book.lastModified()).put("v", 1))
            .put("chapters", chapters)
        GZIPOutputStream(File(dumps, book.name + ".json.gz").outputStream().buffered())
            .use { it.write(root.toString().toByteArray()) }
    }
    return written
}

/** One book per query: inflate the dump, parse it, scan it - what `BookSearch.run` does per book. */
private fun searchAll(books: List<File>, dumps: File, queries: List<String>): Int {
    var hits = 0
    for (b in books) {
        val f = File(dumps, b.name + ".json.gz")
        if (!f.exists()) continue
        val json = GZIPInputStream(f.inputStream().buffered()).use { it.readBytes() }
        val chapters = JSONObject(String(json)).optJSONArray("chapters") ?: continue
        for (q in queries) hits += SearchScan.scan(chapters, q, 6).size
    }
    return hits
}

/** Harness scaffolding: the XHTML the dump holds, as text. Not shipped, not measured as app work. */
private fun extractText(bytes: ByteArray): String {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { isExpandEntityReferences = false }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }
    // A chapter's own DOCTYPE is allowed here (a fixture file, read by the harness); external
    // entities stay off, and the parser's complaints about them go nowhere.
    val builder = factory.newDocumentBuilder().apply {
        setEntityResolver { _, _ -> org.xml.sax.InputSource(java.io.StringReader("")) }
        setErrorHandler(object : org.xml.sax.helpers.DefaultHandler() {
            override fun error(e: org.xml.sax.SAXParseException) = Unit
            override fun fatalError(e: org.xml.sax.SAXParseException) = Unit
            override fun warning(e: org.xml.sax.SAXParseException) = Unit
        })
    }
    val doc = runCatching { builder.parse(ByteArrayInputStream(bytes)) }.getOrNull() ?: return ""
    val root = doc.documentElement ?: return ""
    val sb = StringBuilder(bytes.size / 2)
    fun walk(n: Node) {
        when (n.nodeType) {
            Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> sb.append(n.nodeValue).append(' ')
            else -> {
                var c = n.firstChild
                while (c != null) {
                    walk(c)
                    c = c.nextSibling
                }
            }
        }
    }
    walk(root)
    return sb.toString()
}
