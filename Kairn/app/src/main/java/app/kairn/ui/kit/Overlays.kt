package app.kairn.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.R
import app.kairn.ui.theme.A
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.Glass
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The dim behind a sheet, in one place. Two paths draw sheets - the AGSL lens on 13+, Material's
 * [ModalBottomSheet] everywhere else - and a reader should never be able to tell which one their phone picked
 * by how dark the page went behind it.
 */
internal const val SHEET_SCRIM_LENS = 0.20f      // glass that shows the page: the backdrop is the point
internal const val SHEET_SCRIM_SOLID = 0.34f     // glass with no blur: nothing to see through, so dim more
internal const val SHEET_SCRIM_PLAIN = 0.55f     // Solid theme

/**
 * The handle on a sheet. It used to be drawn twice - a flat white bar on the frost path, a gradient pill on the
 * lens path - so the same sheet wore two different handles depending on the phone. Light falls from above onto
 * the top edge and the lower half falls away, which is the only way a 4dp bar reads as a piece of glass.
 */
@Composable
internal fun SheetGrabber(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    val paint = if (glass) {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xA8FFFFFF), Color(0x3DFFFFFF))), shape)
    } else {
        Modifier.background(K.grab, shape)
    }
    Box(modifier.size(40.dp, 4.dp).clip(shape).then(paint))
}

/**
 * Glass sheet. The glass is the sheet's own surface: never nest a rounded glass surface inside the
 * ModalBottomSheet, which already clips it.
 *
 * With Glass chosen and a Haze source above it, the sheet is frosted: the shelf behind it is really blurred and
 * tinted, the way a pane over a bookshelf behaves. The panel is transparent so the blur reaches the sheet's whole
 * area - which is also why the grabber moves inside it, since a grabber drawn by Material would sit on nothing.
 * Solid keeps an opaque sheet, and so does the reader, whose WebView cannot be captured.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KSheet(onDismiss: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val haze = LocalHaze.current
    val frost = haze != null && glass && hazeFrostAvailable()
    val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = when {
            frost -> Color.Transparent
            glass -> Glass.sheetSolid
            else -> K.surf
        },
        // Frost is the backdrop: dimming it as hard as an opaque sheet would hide the very thing being shown.
        scrimColor = Color.Black.copy(
            alpha = when { frost -> SHEET_SCRIM_LENS; glass -> SHEET_SCRIM_SOLID; else -> SHEET_SCRIM_PLAIN },
        ),
        shape = shape,
        dragHandle = {
            if (!frost) SheetGrabber(Modifier.padding(top = 10.dp, bottom = 14.dp))
        },
    ) {
        Column(
            Modifier
                .then(if (frost) Modifier.frosted(haze!!, shape, Glass.sheetFrost) else Modifier)
                .padding(horizontal = Dim.screenPad.dp).padding(bottom = 22.dp).navigationBarsPadding().imePadding(),
        ) {
            if (frost) Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
                SheetGrabber()
            }
            if (title != null) Text(title, style = KType.h2, modifier = Modifier.padding(bottom = 12.dp))
            content()
        }
    }
}

/** Action sheet row. */
@Composable
fun KAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, danger: Boolean = false, divider: Boolean = true) {
    Column {
        if (divider) HorizontalDivider(color = K.line)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, null, tint = if (danger) K.danger else K.mut, modifier = Modifier.size(22.dp))
            Text(label, style = KType.title, color = if (danger) K.danger else K.txt)
        }
    }
}

/**
 * The one question the app asks before something cannot be taken back.
 *
 * Material's AlertDialog brings Material's typography, so the only confirmation on a book used to arrive in
 * Roboto in a Manrope app - and its body was the toast's own past-tense sentence ("Removed. The file itself was
 * not touched.") printed under a question that had not been answered yet. Shape and wording live here now, so the
 * three places that remove a book cannot drift apart again.
 */
@Composable
fun KConfirm(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = KType.h2) },
        text = { Text(body, style = KType.body.copy(color = K.mut)) },
        confirmButton = {
            TextButton({ onConfirm() }) { Text(confirm, style = KType.title, color = if (danger) K.danger else A.accent) }
        },
        dismissButton = { TextButton({ onDismiss() }) { Text(stringResource(R.string.s_cancel), style = KType.title, color = K.mut) } },
        containerColor = K.surf2,
        shape = RoundedCornerShape(22.dp),
    )
}

/**
 * Toast: a light pill near the bottom that fades after a moment. It can carry one action (Undo), and it can
 *  be swiped away — a pill over the page that ignores a swipe reads as a stuck one. A plain message said
 *  while another shows waits (up to [WAITING_MAX]) instead of replacing it. */
class ToastState {
    var message by mutableStateOf<String?>(null); private set
    private var actionLabel by mutableStateOf<String?>(null)
    private var pending: (() -> Unit)? = null
    private var stamp by mutableIntStateOf(0)
    private var lifeMs by mutableLongStateOf(SHORT_MS)
    private val waiting = ArrayDeque<Pair<String, String?>>()

    fun show(text: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        if (message != null && action == null) {
            if (waiting.size >= WAITING_MAX) waiting.removeFirst()
            waiting.addLast(text to null)
            return
        }
        message = text
        this.actionLabel = if (action != null) actionLabel else null
        pending = action
        lifeMs = if (action != null) LONG_MS else SHORT_MS
        stamp++
    }

    fun dismiss() {
        if (message == null) return
        pending = null; actionLabel = null; message = null
        val next = waiting.removeFirstOrNull() ?: return
        message = next.first
        lifeMs = SHORT_MS
        stamp++
    }

    private fun fire() {
        val a = pending
        dismiss()
        a?.invoke()
    }

    @Composable fun Host(modifier: Modifier = Modifier) {
        // Keep the last text: when `message` goes null the exit animation still draws the pill.
        val last = remember { arrayOf("") }
        message?.let { last[0] = it }
        val drag = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val slop = with(androidx.compose.ui.platform.LocalDensity.current) { 80.dp.toPx() }
        LaunchedEffect(stamp) { drag.snapTo(0f); if (message != null) { delay(lifeMs); dismiss() } }
        AnimatedVisibility(
            message != null, modifier,
            enter = fadeIn(Motion.enter) + slideInVertically(Motion.enterInt) { it / 2 },
            exit = fadeOut(Motion.fade) + slideOutVertically(Motion.exitInt) { it / 2 },
        ) {
            // In Glass the pill is a piece of glass like everything else: the same rim, the same cast from the wash.
            // It keeps a near-opaque fill on purpose - a message that is hard to read over a book cover is not a
            // message - so the glass is in the edge and the tint, not in the transparency.
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.padding(horizontal = 20.dp).shadow(10.dp, shape)
                    .then(
                        if (glass) Modifier.glassSurface(shape, fill = K.toastBg.copy(alpha = 0.92f), hairline = Color(0x2EFFFFFF))
                        else Modifier.background(K.toastBg, shape)
                    )
                    // The swipe follows the finger and, past 80dp, takes the pill with it. It consumes the
                    // drag: the reader pages a chapter on any horizontal flick, and a swipe meant for the
                    // pill must not turn the page under it.
                    .offset { IntOffset(drag.value.roundToInt(), 0) }
                    .graphicsLayer { alpha = 1f - (abs(drag.value) / (slop * 4)).coerceIn(0f, .55f) }
                    .pointerInput(stamp) {
                        detectHorizontalDragGestures(
                            onDragEnd = { if (abs(drag.value) > slop) dismiss() else scope.launch { drag.animateTo(0f) } },
                            onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            onHorizontalDrag = { change, dx -> change.consume(); scope.launch { drag.snapTo(drag.value + dx) } },
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 13.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(last[0], color = K.toastInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                actionLabel?.let { label ->
                    // 48dp tall, not a strip of 15sp text: the toast's only action has a five-second life.
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 14.dp)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { fire() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = Color(0xFF0B6E55), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }

    private companion object {
        const val SHORT_MS = 2600L
        const val LONG_MS = 5000L      // an action (Undo) has to stay long enough to be pressed
        const val WAITING_MAX = 3
    }
}
val LocalToast = staticCompositionLocalOf { ToastState() }

/** Small anchored menu with a check on the active item. */
@Composable
fun KMenu(expanded: Boolean, onDismiss: () -> Unit, items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    DropdownMenu(expanded, onDismiss, containerColor = K.surf2, shape = RoundedCornerShape(16.dp)) {
        items.forEachIndexed { i, (label, active) ->
            DropdownMenuItem(
                text = { Text(label, fontWeight = FontWeight.SemiBold, color = if (active) A.accent else K.txt) },
                trailingIcon = { if (active) Icon(Icons.Default.Check, null, tint = A.accent) },
                onClick = { onPick(i); onDismiss() },
            )
        }
    }
}
