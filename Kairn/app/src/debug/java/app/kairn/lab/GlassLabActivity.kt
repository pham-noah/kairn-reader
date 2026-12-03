package app.kairn.lab

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kairn.ui.kit.LensedSheetHost
import app.kairn.ui.theme.K

/**
 * DEBUG ONLY. A bench for the shipped lens: `LensedSheetHost` over a shelf, opened and closed by a button.
 *
 * The shader no longer lives here. It was tuned here, then moved into `ui/kit/Lens.kt`, and a second copy in the
 * lab would drift from the one that ships - which would make a bench that proves nothing. What is left is the
 * part no JVM test can do: whether the real lens, with its real rect and its real motion, reads as glass on a
 * real GPU, and what it costs there.
 *
 * The library's own sheet opens on a long press, and `adb shell input` cannot hold one down; this bench is how
 * the sheet gets on screen for a screenshot.
 *
 * Nothing here ships: this is src/debug, and its launcher entry is debug-only.
 */
class GlassLabActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                GlassLab()
            } else {
                Text(
                    "AGSL needs Android 13 (API 33). This phone is API ${Build.VERSION.SDK_INT}.",
                    color = K.txt,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun GlassLab() {
    var open by remember { mutableStateOf(true) }
    var liquid by remember { mutableStateOf(true) }

    LensedSheetHost(
        flow = if (liquid) 1f else 0f,
        sheet = if (open) {
            {
                Text("Solenoid", color = K.txt, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                Text("Mircea Cărtărescu", color = Color(0xFF9EB0BD), fontSize = 15.sp)
                Spacer(Modifier.height(20.dp))
                Text("Continue reading", color = K.txt, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                Text("Add to collection", color = K.txt, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                Text("Remove from library", color = K.dim, fontSize = 16.sp)
                Spacer(Modifier.height(24.dp))
            }
        } else null,
        onDismiss = { open = false },
        title = "About this book",
    ) {
        Shelf()
    }

    // Controls, outside the lens and at the top, where the sheet cannot reach them: a bench, not a design.
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
        Column(
            Modifier.fillMaxWidth().padding(top = 34.dp).background(Color(0xF2101418))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sheet", color = K.txt, fontSize = 14.sp, modifier = Modifier.width(84.dp))
                TextButton(onClick = { open = !open }) { Text(if (open) "Open" else "Closed", color = K.mint) }
                Spacer(Modifier.weight(1f))
                Text("Liquid motion", color = K.txt, fontSize = 14.sp)
                Switch(checked = liquid, onCheckedChange = { liquid = it })
            }
            Text(
                if (liquid) "the lens flows and trails its own motion"
                else "still glass: plain refraction, no trail",
                color = K.dim, fontSize = 12.sp,
            )
        }
    }
}

/** A shelf with real edges, because a lens has nothing to bend on a flat page. */
@Composable
private fun Shelf() {
    val covers = listOf(
        "The Peregrine" to Color(0xFFCE6040),
        "Anna Karenina" to Color(0xFF3870B0),
        "Solenoid" to Color(0xFF9660B4),
        "Piranesi" to Color(0xFF489E7C),
        "Stoner" to Color(0xFFBE963E),
        "The Waves" to Color(0xFF46A8BA),
        "Middlemarch" to Color(0xFF8A5A8A),
        "Ulysses" to Color(0xFF3F7A6A),
        "Shadow Slave" to Color(0xFF6A6AB0),
    )
    Column(
        Modifier
            .fillMaxSize()
            .background(K.bg)
            .padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 20.dp),
    ) {
        Text(
            "Library",
            color = K.txt,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        for (row in 0 until 3) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                for (col in 0 until 3) {
                    val (title, colour) = covers[row * 3 + col]
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colour),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text("J. A. Baker", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
