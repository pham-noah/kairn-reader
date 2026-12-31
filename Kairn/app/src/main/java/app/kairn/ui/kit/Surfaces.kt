package app.kairn.ui.kit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.kairn.ui.theme.A
import app.kairn.ui.theme.Dim
import app.kairn.ui.theme.K
import app.kairn.ui.theme.KType
import app.kairn.ui.theme.glass
import app.kairn.ui.theme.glassSurface
import app.kairn.ui.theme.glassWell
import app.kairn.ui.theme.solidSurface
import app.kairn.ui.theme.solidWell

@Composable
fun KCard(modifier: Modifier = Modifier, padding: Int = 0, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Dim.card.dp)
    val surface = if (glass) modifier.fillMaxWidth().glassSurface(shape)
                  else modifier.fillMaxWidth().solidSurface(shape)
    Column(surface.padding(padding.dp), content = content)
}

/**
 * A well: the recessed surface a card puts inside itself (a stat tile, a chart floor). Glass carves it with a dark
 * translucent tint; Solid drops to the same base the app sits on, so the card reads as one panel with holes in it
 * rather than a stack of slightly different greys.
 */
@Composable
fun Modifier.insetWell(shape: Shape): Modifier =
    if (glass) glassWell(shape) else solidWell(shape)

/** Group: a small bold label above a card or pill group. */
@Composable
fun KGroup(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.padding(top = 22.dp)) {
        Text(label, style = KType.label, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        content()
    }
}

/** Row: leading icon, title + subtitle, trailing slot. Hairline above when [divider]. */
@Composable
fun KRow(
    title: String, modifier: Modifier = Modifier, subtitle: String? = null, leading: ImageVector? = null,
    divider: Boolean = false, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    Column(modifier) {
        if (divider) HorizontalDivider(color = K.line)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).then(
                if (onClick != null) Modifier.clickable(role = Role.Button) { haptics.tick(); onClick() } else Modifier,
            )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leading != null) Icon(leading, null, tint = K.mut, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = KType.title)
                if (subtitle != null) Text(subtitle, style = KType.small)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun KChevron() = Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = K.dim, modifier = Modifier.size(20.dp))

/** Text input. */
@Composable
fun KField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", label: String? = null, singleLine: Boolean = true, leading: ImageVector? = null, minLines: Int = 1, keyboard: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text, onFocusChange: ((Boolean) -> Unit)? = null, error: String? = null) {
    Column(modifier) {
        if (label != null) Text(label, style = KType.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp))
        OutlinedTextField(
            value, onChange,
            (if (onFocusChange != null) Modifier.onFocusChanged { onFocusChange(it.isFocused) } else Modifier)
                .then(if (glass) Modifier.fillMaxWidth().glassWell(RoundedCornerShape(Dim.field.dp)) else Modifier.fillMaxWidth().heightIn(min = 46.dp)),
            singleLine = singleLine, minLines = minLines,
            isError = error != null,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboard),
            placeholder = { Text(placeholder, color = K.dim) },
            leadingIcon = leading?.let { { Icon(it, null, tint = K.dim) } },
            shape = RoundedCornerShape(Dim.field.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (glass) Color.Transparent else K.bg,
                unfocusedContainerColor = if (glass) Color.Transparent else K.bg,
                focusedBorderColor = if (glass) Color.Transparent else A.accent,
                unfocusedBorderColor = if (glass) Color.Transparent else K.line,
                errorBorderColor = K.danger,
                errorTextColor = K.danger,
                cursorColor = A.accent, focusedTextColor = K.txt, unfocusedTextColor = K.txt,
            ),
        )
        if (error != null) Text(error, style = KType.small.copy(color = K.danger), modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    }
}
