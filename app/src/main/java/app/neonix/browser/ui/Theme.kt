package app.neonix.browser.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.neonix.browser.R

/** Palette di Neonix: la stessa della versione per PC. */
object Neo {
    val frame = Color(0xFF07070C)
    val bg = Color(0xFF0B0B12)
    val toolbar = Color(0xFF13131C)
    val surface = Color(0xFF1C1C28)
    val surface2 = Color(0xFF252534)
    val surface3 = Color(0xFF2E2E40)
    val popover = Color(0xFF181823)
    val text = Color(0xFFECECF6)
    val text2 = Color(0xFFA9A9C0)
    val text3 = Color(0xFF6F6F89)
    val danger = Color(0xFFFF8AA0)
}

data class Accent(val name: String, val a1: Color, val a2: Color, val a3: Color) {
    val brush: Brush get() = Brush.linearGradient(listOf(a1, a3, a2))
    val horizontal: Brush get() = Brush.horizontalGradient(listOf(a1, a3, a2))
}

val ACCENTS = linkedMapOf(
    "cyber" to Accent("Cyber", Color(0xFF00F0FF), Color(0xFFFF2BD6), Color(0xFF7A5CFF)),
    "toxic" to Accent("Toxic", Color(0xFF39FF14), Color(0xFF00FFA3), Color(0xFFB4FF00)),
    "inferno" to Accent("Inferno", Color(0xFFFF3D00), Color(0xFFFF0055), Color(0xFFFFB300)),
    "ultra" to Accent("Ultraviolet", Color(0xFFB026FF), Color(0xFFFF4DF0), Color(0xFF4D7CFF)),
    "ice" to Accent("Ice", Color(0xFF7DF9FF), Color(0xFF3D7BFF), Color(0xFFC6F4FF)),
)

val LocalAccent = staticCompositionLocalOf { ACCENTS.getValue("cyber") }

@OptIn(ExperimentalTextApi::class)
val Orbitron = FontFamily(
    Font(R.font.orbitron, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
    Font(R.font.orbitron, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

@Composable
fun NeonixTheme(accentKey: String, content: @Composable () -> Unit) {
    val accent = ACCENTS[accentKey] ?: ACCENTS.getValue("cyber")
    val scheme = darkColorScheme(
        primary = accent.a1,
        onPrimary = Color(0xFF06060A),
        secondary = accent.a2,
        tertiary = accent.a3,
        background = Neo.bg,
        onBackground = Neo.text,
        surface = Neo.popover,
        onSurface = Neo.text,
        surfaceVariant = Neo.surface,
        onSurfaceVariant = Neo.text2,
        surfaceContainer = Neo.popover,
        surfaceContainerHigh = Neo.surface,
        surfaceContainerHighest = Neo.surface2,
        outline = Neo.surface3,
        error = Neo.danger,
    )
    CompositionLocalProvider(LocalAccent provides accent) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
