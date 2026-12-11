package fr.diabetcare.confident.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Couleurs apaisantes de la maquette : vert d'eau, fonds doux ; clair ou sombre selon le téléphone. */
private val Clair = lightColorScheme(
    primary = Color(0xFF3B7C74),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F0EE),
    onPrimaryContainer = Color(0xFF1D3B37),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1D2330),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF1D2330),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceVariant = Color(0xFFEEF0F4),
    onSurfaceVariant = Color(0xFF6B7385),
    outlineVariant = Color(0xFFE6E8EE),
    tertiary = Color(0xFF3A9D6E),
)

private val Sombre = darkColorScheme(
    primary = Color(0xFF7CC4B8),
    onPrimary = Color(0xFF0E2421),
    primaryContainer = Color(0xFF1F2E2C),
    onPrimaryContainer = Color(0xFFCBE9E3),
    background = Color(0xFF12151B),
    onBackground = Color(0xFFE8EBF1),
    surface = Color(0xFF12151B),
    onSurface = Color(0xFFE8EBF1),
    surfaceContainer = Color(0xFF1A1E26),
    surfaceContainerHigh = Color(0xFF1A1E26),
    surfaceVariant = Color(0xFF252B36),
    onSurfaceVariant = Color(0xFF8D95A7),
    outlineVariant = Color(0xFF2A303B),
    tertiary = Color(0xFF5CC493),
)

@Composable
fun DiabetCareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Sombre else Clair,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(26.dp),
        ),
        content = content,
    )
}
