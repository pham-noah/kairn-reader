package app.kairn.ui.kit

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.data.Book
import app.kairn.data.Status
import app.kairn.ui.theme.A
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KFonts
import app.kairn.ui.theme.coverPalettes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A decoded cover plus the mtime of the file it came from, so a changed file is noticed. */
private class CachedCover(val bmp: ImageBitmap, val stamp: Long)

/** Decoded covers, so a fling never re-decodes a bitmap already seen. Sized in KILOBYTES (1/8 of the app heap), not entries, and keyed by FILE PATH. */
private val coverCache = object : android.util.LruCache<String, CachedCover>(((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()) {
    override fun sizeOf(key: String, value: CachedCover) = (value.bmp.width * value.bmp.height * 4 / 1024).coerceAtLeast(1)
}

/** Decodes a cover downsampled to roughly the size it is drawn at (the Library grid cell is ~310px), so a 1000px bitmap is never scaled into a cell. */
private fun decodeCover(file: File, maxDim: Int = 384): ImageBitmap? = runCatching {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxDim || bounds.outHeight / (sample * 2) >= maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(file.path, opts)?.asImageBitmap()
}.getOrNull()

/**
 * Loads (and caches) the bitmap a cell should draw: the cover if the file is there, the full cover as a
 * Off the main thread, and re-decodes only when the file's mtime moved - a warm cache hit costs one stat.
 */
private suspend fun loadCover(key: String, cover: File, fallback: File?, hit: CachedCover?): ImageBitmap? =
    withContext(Dispatchers.IO) {
        val src = if (cover.exists()) cover else fallback
        if (src == null || !src.exists()) return@withContext null
        val stamp = src.lastModified()
        if (hit != null && hit.stamp == stamp) return@withContext hit.bmp
        val decoded = decodeCover(src) ?: return@withContext null
        coverCache.put(key, CachedCover(decoded, stamp))
        decoded
    }

/**
 * Cover: 2:3, rounded 8/12/12/8, spine highlight, drop shadow, progress strip and status badge (mint check = finished, amber = needs attention); embedded cover if present, else a generated gradient.
 * Takes the cover path as a String rather than a File: `File` is unstable to Compose, so a File parameter made every cover cell unskippable.
 */
@Composable
fun KCover(
    book: Book, coverPath: String, modifier: Modifier = Modifier,
    compact: Boolean = false, showBadge: Boolean = true, fallbackPath: String? = null,
    /** The bottom strip, for the shelf. A sheet that prints the percentage underneath does not need it too. */
    showProgress: Boolean = true,
    /** Held down by the cell around it. The artwork swells under the glass; the strip and the badge do not. */
    pressed: Boolean = false,
) {
    val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 8.dp)
    // A cover is the one surface in the app with real detail behind the glass - a photograph, a typeface, the
    // publisher's colour - so a press magnifies it, the way a lens laid on a page does. 6%, 90 ms down and a
    // damped spring back: enough to feel the artwork move, not enough to read as a zoom, and short enough that
    // the swell is already returning when the grid opens.
    val swell by animateFloatAsState(
        if (pressed) 1.06f else 1f,
        animationSpec = if (pressed) Motion.pressDown else Motion.release,
        label = "coverSwell",
    )
    // The meter catches the same press: one pass of light along the filled part, 520 ms. Only while a finger is
    // down - a shelf of two hundred covers each running its own animation would be a light show, not a material.
    val sheen = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        if (pressed) { sheen.snapTo(0f); sheen.animateTo(1f, tween(520, easing = LinearEasing)) } else sheen.snapTo(0f)
    }
    val coverFile = remember(coverPath) { File(coverPath) }
    val fallbackFile = remember(fallbackPath) { fallbackPath?.let { File(it) } }
    val key = book.id
    // Show a cached bitmap instantly (no IO in composition), then re-check the file OFF the main thread and
    // passes the small thumbnail; until it exists the full cover is used, so a cell is never blank on a first run.
    val hit = remember(coverPath) { coverCache.get(coverPath) }
    // The cached bitmap shows on the first frame; the re-check (mtime, new cover, thumbnail arriving after
    // the full cover) runs off the main thread and writes the result back into state.
    var bmp by remember(coverPath) { mutableStateOf(hit?.bmp) }
    LaunchedEffect(coverPath) { bmp = loadCover(coverPath, coverFile, fallbackFile, hit) }
    val bitmap = bmp        // local: a delegated property cannot be smart-cast
    val (c1, c2) = coverPalettes[(book.title.hashCode().and(0x7fffffff)) % coverPalettes.size]
    // Memoize the fallback gradient: building a Brush per recomposition, per item, per frame is allocation churn while scrolling.
    val fallbackGrad = remember(key, c1, c2) { Brush.linearGradient(listOf(c1, c2)) }
    Box(modifier.aspectRatio(2f / 3f).clip(shape)) {
        // Only the artwork moves. The spine, the meter and the badge are printed on the glass, not under it.
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = swell; scaleY = swell }) {
        if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            Box(Modifier.fillMaxSize().background(fallbackGrad))
            // A compact cover is 46dp wide, which is a 7sp line broken every two or three letters: "The
            // Peregrine" printed there read as "Peregrin/e" with the rest ellipsised, on every list row, next to
            // the row's own title. The generated cover keeps its colour - which is what identifies the book at
            // that size - and stops trying to be a book jacket.
            if (!compact) Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(book.title, fontFamily = KFonts.serif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 14.sp,
                    color = Color.White.copy(alpha = .94f), maxLines = 4, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 0.dp))
                // The badge shares this last line, so the author stops short of it instead of running under it.
                Text(
                    book.author, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = .7f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = if (showBadge && (book.missing || book.broken || book.status == Status.FINISHED)) 26.dp else 0.dp),
                )
            }
        }
        }
        Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp))) { drawRect(Color.White.copy(alpha = .12f), Offset.Zero, Size(3.dp.toPx(), size.height)) }   // spine
        // While the cover is held, the lens edge catches the light the other glass surfaces get.
        if (pressed) Box(Modifier.matchParentSize().border(2.dp, Color.White.copy(alpha = .26f), shape))
        if (showProgress && book.progress > 0f && book.status != Status.FINISHED && !compact) {
            // A black track was invisible twice over: at 35% it vanished into the artwork, and at 62% it matched
            // the page behind the cover, so a half-read book still showed a mint stub of arbitrary length that
            // looked clipped. The track is light instead - 28% white over whatever the cover is - so the meter
            // reads as one strip with a filled end, on navy, brown, olive or a photographed cover alike.
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp)
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 12.dp))
                    .background(Color.White.copy(alpha = .28f)),
            ) {
                Box(
                    Modifier.fillMaxWidth(book.progress.coerceIn(0f, 1f)).fillMaxHeight().background(A.accent)
                        .drawWithContent {
                            drawContent()
                            val v = sheen.value
                            if (v <= 0f || v >= 1f) return@drawWithContent
                            val x = size.width * v
                            val w = 18.dp.toPx()
                            drawRect(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = .55f), Color.Transparent),
                                    startX = x - w, endX = x + w,
                                ),
                            )
                        },
                )
            }
        }
        if (showBadge && !compact) {
            val badge = when { book.missing || book.broken -> Icons.Default.ErrorOutline to K.amber; book.status == Status.FINISHED -> Icons.Default.Check to A.accent; else -> null }
            // Bottom-end, not top-end: the top corner is where the title starts, and a badge there either ate
            // the end of the name or pushed the whole line down until no two covers in a row shared a baseline.
            // The strip below owns the same corner only while a book is in progress, and a badge only appears on
            // books that are not - so the two never want the space at once.
            if (badge != null) Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(22.dp).clip(CircleShape).background(badge.second), contentAlignment = Alignment.Center) {
                Icon(badge.first, null, tint = if (badge.second == K.amber) Color(0xFF2B1C00) else A.ink, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * The Kairn mark used in-app (the Library header, the empty state, onboarding).
 */
@Composable
fun CairnMark(modifier: Modifier = Modifier, size: Int = 30) {
    Canvas(modifier.size(size.dp)) {
        val u = this.size.minDimension / 96f   // SVG viewBox is 96x96
        // x,y,w,h,r and the rotation+pivot are the SVG's own values, in SVG units.
        fun stone(x: Float, y: Float, w: Float, h: Float, r: Float, top: Color, bottom: Color, deg: Float, px: Float, py: Float) {
            val brush = Brush.verticalGradient(listOf(top, bottom), startY = y * u, endY = (y + h) * u)
            rotate(degrees = deg, pivot = Offset(px * u, py * u)) {
                drawRoundRect(brush, topLeft = Offset(x * u, y * u), size = Size(w * u, h * u), cornerRadius = CornerRadius(r * u, r * u))
            }
        }
        // ground line: rect 18,85 60x3 rx 1.5
        drawRoundRect(Color(0xFF3A4046), topLeft = Offset(18f * u, 85f * u), size = Size(60f * u, 3f * u), cornerRadius = CornerRadius(1.5f * u, 1.5f * u))
        // bottom stone: rect 14,62 68x20 rx10, kb #F1F4F2 -> #BFC8CC, rotate(-2 48 72)
        stone(14f, 62f, 68f, 20f, 10f, Color(0xFFF1F4F2), Color(0xFFBFC8CC), -2f, 48f, 72f)
        // middle stone: rect 26,40 46x19 rx9.5, km #C9D0D4 -> #8F9AA0, rotate(3 49 50)
        stone(26f, 40f, 46f, 19f, 9.5f, Color(0xFFC9D0D4), Color(0xFF8F9AA0), 3f, 49f, 50f)
        // top stone: rect 38,20 26x17 rx8.5, kt #A6F0D8 -> #5FCBAA, rotate(-5 51 28)
        stone(38f, 20f, 26f, 17f, 8.5f, Color(0xFFA6F0D8), Color(0xFF5FCBAA), -5f, 51f, 28f)
    }
}
