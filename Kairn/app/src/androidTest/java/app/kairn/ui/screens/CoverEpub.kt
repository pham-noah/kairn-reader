package app.kairn.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * An EPUB 3 with a cover image, written to disk for a device test. The fixtures shipped in `assets/` are
 * text-only on purpose - they exist so a page can be turned - and a cover is the one thing the import path
 * does that needs an image: `saveCover` writes a JPEG, and the thumbnail backfill decodes it. Neither has
 * anything to prove without a book that has one.
 */
internal object CoverEpub {

    private const val CONTAINER = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>"""

    private const val OPF = """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="bookid">urn:uuid:kairn-cover-fixture</dc:identifier>
    <dc:title>A Cover To Scale</dc:title>
    <dc:creator>A Fixture</dc:creator>
    <dc:language>en</dc:language>
    <meta name="cover" content="cover-img"/>
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
    <item id="cover-img" href="cover.png" media-type="image/png" properties="cover-image"/>
  </manifest>
  <spine><itemref idref="ch1"/></spine>
</package>"""

    private val CH1 = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>One</title></head>
<body><h1>One</h1><p>${"A line of text that can be turned into a page. ".repeat(40)}</p></body>
</html>"""

    private const val NAV = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head><title>Contents</title></head>
<body><nav epub:type="toc"><ol><li><a href="ch1.xhtml">One</a></li></ol></nav></body>
</html>"""

    /** A 1200x1800 cover: larger than the 320px thumbnail, so the backfill has to sample it. */
    fun write(dir: File): File {
        val cover = ByteArrayOutputStream().also { out ->
            val bmp = Bitmap.createBitmap(1200, 1800, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(0xFF1F6F5C.toInt())
                val paint = Paint().apply { color = 0xFFE8F3EE.toInt() }
                drawRect(160f, 700f, 1040f, 780f, paint)
            }
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
        }.toByteArray()

        val dest = File(dir, "cover-fixture.epub")
        ZipOutputStream(dest.outputStream().buffered()).use { zip ->
            // The mimetype entry must be first and stored, not deflated, or the file is not an EPUB.
            val mime = "application/epub+zip".toByteArray()
            zip.putNextEntry(ZipEntry("mimetype").apply { method = ZipEntry.STORED; size = mime.size.toLong(); crc = CRC32().apply { update(mime) }.value })
            zip.write(mime); zip.closeEntry()

            fun put(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry()
            }
            put("META-INF/container.xml", CONTAINER)
            put("OEBPS/content.opf", OPF)
            put("OEBPS/ch1.xhtml", CH1)
            put("OEBPS/nav.xhtml", NAV)
            zip.putNextEntry(ZipEntry("OEBPS/cover.png")); zip.write(cover); zip.closeEntry()
        }
        return dest
    }
}
