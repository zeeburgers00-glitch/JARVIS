package ai.jarvis.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * JARVIS visual tokens.
 *
 * Keep the palette centralized so the app can evolve from the current glass
 * foundation into a coherent multi-screen liquid interface without scattering
 * one-off colors and dimensions across composables.
 */
object JarvisPalette {
    val background = Color(0xFF070B16)
    val foreground = Color(0xFFF1F5FF)
    val cyan = Color(0xFF8CEBFF)
    val cyanInk = Color(0xFF06202A)
    val violet = Color(0xFFC4A7FF)
    val violetInk = Color(0xFF21133D)
    val surface = Color(0xCC17243A)
    val surfaceVariant = Color(0xAA24334D)
    val mutedForeground = Color(0xFFC4D0E3)
    val glassBorder = Color(0x66C5E8FF)
    val glassTop = Color(0x553E5D80)
    val glassMiddle = Color(0x221D3150)
    val glassBottom = Color(0x443D2D69)
    val glassButton = Color(0x663A779B)
    val disabledSurface = Color(0x332D3C50)
    val disabledForeground = Color(0xFF8392A8)
    val warning = Color(0xFFFFC66D)
    val error = Color(0xFFFF8B9A)
}

object JarvisDimensions {
    val panelRadius = 26.dp
    val buttonRadius = 18.dp
    val panelVerticalSpacing = 8.dp
    val panelPadding = 18.dp
    val panelElevation = 12.dp
}
