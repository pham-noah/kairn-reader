package app.kairn.ui.kit

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.kairn.ui.theme.LocalHaptics

/** See `docs/adr/0002-haptics.md`. */
class Haptics(private val vibrator: Vibrator?, private val enabled: Boolean) {
    private val amplitude = vibrator?.hasAmplitudeControl() == true

    fun tick() = fire(12L, 120)
    fun toggle() = fire(20L, 190)
    fun longPress() = fire(32L, 255)

    private fun fire(ms: Long, strength: Int) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        val effect = VibrationEffect.createOneShot(
            ms,
            if (amplitude) strength else VibrationEffect.DEFAULT_AMPLITUDE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            v.vibrate(effect)
        }
    }
}

/** The system vibrator, or null on a device that has none (and in previews). */
fun vibratorOf(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(VibratorManager::class.java))?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

@Composable
fun rememberHaptics(): Haptics {
    val enabled = LocalHaptics.current
    val context = LocalContext.current
    return remember(enabled, context) { Haptics(vibratorOf(context), enabled) }
}
