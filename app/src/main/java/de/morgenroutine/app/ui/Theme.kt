package de.morgenroutine.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/*
 * Ruhige Morgenfarben: warmes Leinen, gedämpftes Salbeigrün, sanftes Tonrosa,
 * nebliges Blau. Keine grellen, gesättigten Farben; wenig kaltes Blau-Licht
 * direkt nach dem Aufwachen, warme Töne wie bei einem Sonnenaufgang.
 */
object Morgen {
    val Linen = Color(0xFFF5F0E8)
    val Paper = Color(0xFFFBF8F3)
    val Sage = Color(0xFF6F8F86)
    val SageLight = Color(0xFFDCE6E1)
    val Clay = Color(0xFFC9A68E)
    val ClayLight = Color(0xFFF1E1D5)
    val Mist = Color(0xFF8A9BB5)
    val Ink = Color(0xFF3D4549)
    val Dusk = Color(0xFF2E3A4B)
    val Cream = Color(0xFFF7F1E8)
}

private val LightColors = lightColorScheme(
    primary = Morgen.Sage,
    onPrimary = Color.White,
    primaryContainer = Morgen.SageLight,
    onPrimaryContainer = Color(0xFF2C3B36),
    secondary = Morgen.Clay,
    onSecondary = Color.White,
    secondaryContainer = Morgen.ClayLight,
    onSecondaryContainer = Color(0xFF4A3A2F),
    tertiary = Morgen.Mist,
    background = Morgen.Linen,
    onBackground = Morgen.Ink,
    surface = Morgen.Paper,
    onSurface = Morgen.Ink,
    surfaceVariant = Color(0xFFECE5DA),
    onSurfaceVariant = Color(0xFF5E6668),
    surfaceContainer = Color(0xFFF8F3EC),
    surfaceContainerHigh = Color(0xFFF3EDE4),
    surfaceContainerHighest = Color(0xFFEDE6DC),
    outline = Color(0xFFB9B1A5),
    outlineVariant = Color(0xFFDDD5C9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DBAB0),
    onPrimary = Color(0xFF1E2B27),
    primaryContainer = Color(0xFF3A4B46),
    onPrimaryContainer = Color(0xFFDCE6E1),
    secondary = Color(0xFFD9B9A2),
    onSecondary = Color(0xFF3A2C22),
    secondaryContainer = Color(0xFF4F4036),
    onSecondaryContainer = Color(0xFFF1E1D5),
    tertiary = Color(0xFFA9B7CC),
    background = Color(0xFF1F2429),
    onBackground = Color(0xFFE6E1D9),
    surface = Color(0xFF252B31),
    onSurface = Color(0xFFE6E1D9),
    surfaceVariant = Color(0xFF333B42),
    onSurfaceVariant = Color(0xFFC3C0B8),
    surfaceContainer = Color(0xFF2A3137),
    surfaceContainerHigh = Color(0xFF30373E),
    surfaceContainerHighest = Color(0xFF363E45),
    outline = Color(0xFF7D857F),
    outlineVariant = Color(0xFF454D53),
)

/** Sanfter Sonnenaufgang: Dämmerblau oben, Pfirsich am Horizont. */
val DawnGradient = Brush.verticalGradient(
    listOf(Color(0xFF2E3A4B), Color(0xFF55637A), Color(0xFFA9918F), Color(0xFFE5C6AC))
)

@Composable
fun MorgenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
