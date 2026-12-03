package app.kairn.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.ui.theme.A
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.Glass
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface
import app.kairn.ui.theme.solidSurface

enum class KButtonStyle { Primary, Secondary, Danger, Ghost }

/** Button: 14dp radius, 50dp tall (40dp small), full width unless [small]. */
@Composable
fun KButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    style: KButtonStyle = KButtonStyle.Primary, small: Boolean = false,
    icon: ImageVector? = null, enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(Dim.radiusBtn.dp)
    val (bg, fg, border) = when (style) {
        KButtonStyle.Primary -> Triple(A.accent, A.ink, null)
        KButtonStyle.Secondary -> Triple(if (glass) Color.Transparent else K.surf2, K.txt, if (glass) Glass.hairline else K.line)
        KButtonStyle.Danger -> Triple(K.danger.copy(alpha = .10f), K.danger, K.danger.copy(alpha = .30f))
        KButtonStyle.Ghost -> Triple(Color.Transparent, K.mut, null)
    }
    // The 40dp pill keeps its look; the touch area underneath it is the 48dp minimum.
    val base = modifier.then(if (small) Modifier else Modifier.fillMaxWidth())
        .heightIn(min = (if (small) Dim.btnSmall else if (style == KButtonStyle.Ghost) Dim.tap else Dim.btn).dp)
        .then(if (small) Modifier.minimumInteractiveComponentSize() else Modifier)
    val surface =
        when {
            // The primary action is the accent itself: a flat fill, no glow under it and no white outline on
            // it. It is already the brightest thing on the screen, which is the whole reason it can be flat.
            style == KButtonStyle.Primary -> base.clip(shape).background(A.accent)
            glass && style == KButtonStyle.Secondary -> base.glassSurface(shape, fill = Glass.fill)
            glass && style == KButtonStyle.Danger -> base.glassSurface(shape, fill = K.danger.copy(alpha = .16f), hairline = K.danger.copy(alpha = .30f))
            style == KButtonStyle.Secondary -> base.solidSurface(shape, fill = K.surf2, elevation = 4.dp)
            else -> base.clip(shape).background(bg).then(if (border != null) Modifier.border(BorderStroke(1.dp, border), shape) else Modifier)
        }
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    Row(
        surface.alpha(if (enabled) 1f else .45f).pressFeedback(interaction)
            // The primary is the accent itself; a full sweep would bleach it. Half strength still says "I felt that".
            .pressLight(interaction, shape, if (style == KButtonStyle.Primary) 0.6f else 1f)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled, role = Role.Button, onClick = { haptics.tick(); onClick() },
            )
            .padding(horizontal = if (small) 16.dp else 22.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = if (small) KType.button.copy(fontSize = 15.sp) else KType.button, color = fg)
    }
}

/** Icon button: 44dp circle; [bordered] adds the surface fill + hairline. */
@Composable
fun KIconButton(
    icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    bordered: Boolean = false, tint: Color = K.txt, size: Int = Dim.tap,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    // The circle may be drawn smaller than the touch minimum (a dense row of reorder chevrons), but a 38dp circle
    // must not be a 38dp target: the box around it keeps the tap area and the glyph stays the size the row wants.
    Box(
        modifier.sizeIn(minWidth = Dim.tap.dp, minHeight = Dim.tap.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size.dp).pressFeedback(interaction, pressedScale = 0.90f).clip(CircleShape)
                .then(
                    if (bordered && glass) Modifier.glassSurface(CircleShape, fill = Glass.fill)
                    else if (bordered) Modifier.solidSurface(CircleShape, elevation = 3.dp)
                    else Modifier
                )
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button, onClick = { haptics.tick(); onClick() },
                )
                .pressLight(interaction, CircleShape, 0.9f),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
    }
}
