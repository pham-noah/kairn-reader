package app.kairn.ui.kit

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.R
import app.kairn.ui.theme.A
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.Glass
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface

/** Tabs carry a string RESOURCE, not a literal: the nav bar is the first thing a translation loses. */
enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    Library(R.string.tab_library, Icons.Default.AutoStories),
    Collections(R.string.tab_collections, Icons.Default.CollectionsBookmark),
    Settings(R.string.tab_settings, Icons.Default.Settings),
}

/**
 * Bottom nav: three tabs, a stepped fill behind the selected icon.
 *
 * It floats over the content rather than sitting in a row beneath it: on Android 12+ the plate is frosted, and a
 * frost with nothing behind it is a grey rectangle. [modifier] is where the shell puts `align(BottomCenter)` and
 * measures the plate, so the screens can keep their last row clear of it.
 */
@Composable
fun KNavBar(selected: Tab?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val haze = LocalHaze.current
    val plate = RoundedCornerShape(18.dp)
    val framed = modifier.padding(horizontal = 14.dp, vertical = 8.dp)
    val bar = when {
        !glass -> modifier.background(K.bg)
        haze != null && hazeFrostAvailable() -> framed.frosted(haze, plate, Glass.fill, plateFrostStyle)
        else -> framed.glassSurface(plate, fill = Glass.fill)
    }
    Column(if (glass) modifier.fillMaxWidth() else bar) {
        if (!glass) HorizontalDivider(color = K.line)
        Column(bar) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = if (glass) 6.dp else 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Tab.entries.forEach { t ->
                    val on = t == selected
                    val name = stringResource(t.label)
                    // Past 1.75x there is no room left for the word: "Collections" fills its whole third of the
                    // bar and the three labels run together. The type scale belongs to the reader, so the bar
                    // gives way instead - the icon keeps the tab and carries the name for a screen reader.
                    val captioned = LocalDensity.current.fontScale < 1.75f
                    // 160 ms on the selection: the pill and the tint travel together, so a tab change reads as
                    // one movement rather than a colour swap and a jump.
                    // 80 ms, not 160: the pill has to arrive with the screen, and the screen now takes 85.
                    val pillAlpha by animateFloatAsState(if (on) 1f else 0f, tween(80), label = "pill")
                    val pillTint by animateColorAsState(
                        if (on) A.accent.copy(alpha = .14f) else Color.Transparent,
                        tween(80), label = "pillSolid",
                    )
                    val ink by animateColorAsState(if (on) A.accent else K.mut, tween(80), label = "ink")
                    // The tab is a small target that only ever changes a screen, so it sinks like a button.
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
                            .pressFeedback(interaction, pressedScale = 0.93f)
                            // A tab is touched more often than anything else on the screen, and it was the one
                            // control with no light on it: the pill answered, the tab itself did not.
                            .pressLight(interaction, RoundedCornerShape(18.dp), 0.7f)
                            .selectable(interactionSource = interaction, indication = LocalIndication.current, selected = on, role = Role.Tab) { onSelect(t) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        // The selected tab sits on a small piece of glass, not a flat wash: a gradient that
                        // catches the light at its top edge and a rim where the surface turns away. It was the
                        // last control in the bar that was painted while the bar itself was material.
                        Box(
                            Modifier.size(56.dp, 30.dp).clip(RoundedCornerShape(9.dp))
                                .then(
                                    if (glass) {
                                        Modifier
                                            .background(
                                                Brush.verticalGradient(listOf(Color(0x3DFFFFFF), Color(0x14FFFFFF))),
                                                RoundedCornerShape(9.dp), alpha = pillAlpha,
                                            )
                                            .border(1.dp, Color.White.copy(alpha = 0.16f * pillAlpha), RoundedCornerShape(9.dp))
                                    } else {
                                        Modifier.background(pillTint)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(t.icon, if (captioned) null else name, tint = ink, modifier = Modifier.size(22.dp))
                        }
                        // Nav label contrast on the glass panel: K.mut is 6.56:1. Nothing smaller or dimmer
                        // goes on the primary navigation.
                        // One line, ellipsised: at 2x type "Collections" wrapped inside a weighted third of the
                        // bar and the label broke out of its tab. The icon is the tab; the word is a caption, and
                        // a caption does not wrap a navigation bar.
                        if (captioned) Text(
                            name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** Sub-header: back button + title (+ optional subtitle) for pushed screens. */
@Composable
fun KSubHeader(title: String, onBack: () -> Unit, subtitle: String? = null) {
    // A pushed screen's header wears the same material as everything else: edge to edge, the status bar inside
    // it, the bottom corners curled away. It used to be the one surface in the app with no glass on it, so
    // Catalog, Backup and Add Books each broke the run of the material at their very first row.
    val haze = LocalHaze.current
    val shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
    val plate = when {
        !glass -> Modifier
        haze != null && hazeFrostAvailable() -> Modifier.frosted(haze, shape, Glass.fill, plateFrostStyle)
        else -> Modifier.glassSurface(shape, fill = Glass.fill)
    }
    Column(plate.fillMaxWidth()) {
        Row(
            Modifier.statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            KIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.s_back), onBack)
            Column { Text(title, style = KType.h2); if (subtitle != null) Text(subtitle, style = KType.small) }
        }
    }
}

/** Screen title row used by the three tabs (title left, actions right). */
@Composable
fun KScreenHeader(title: String, modifier: Modifier = Modifier, leading: @Composable (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        leading?.invoke()
        Text(title, style = KType.h1, modifier = Modifier.weight(1f))
        actions()
    }
}
