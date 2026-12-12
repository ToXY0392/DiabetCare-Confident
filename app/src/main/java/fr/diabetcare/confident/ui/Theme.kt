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

/*
 * Palette de la maquette (design/maquette-chat.html) :
 * papier (fond), encre (texte et boutons pleins), graphite (texte secondaire), brume (pastilles, bulles),
 * filet (traits), glacier (accent : capteur, liens, « Enchanté »).
 */
private val Clair = lightColorScheme(
    primary = Color(0xFF1A1C1E),            // encre : boutons pleins
    onPrimary = Color(0xFFFBFBFA),
    primaryContainer = Color(0xFFEEF0F1),   // brume
    onPrimaryContainer = Color(0xFF1A1C1E),
    secondary = Color(0xFF2F6F73),          // glacier
    onSecondary = Color(0xFFFBFBFA),
    tertiary = Color(0xFF2F6F73),           // glacier (point du capteur)
    background = Color(0xFFFBFBFA),         // papier
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFBFBFA),
    onSurface = Color(0xFF1A1C1E),
    surfaceContainer = Color(0xFFFBFBFA),
    surfaceContainerHigh = Color(0xFFFBFBFA),
    surfaceVariant = Color(0xFFEEF0F1),     // brume
    onSurfaceVariant = Color(0xFF6E7378),   // graphite
    outline = Color(0xFF9AA0A5),            // pâle
    outlineVariant = Color(0xFFE3E5E7),     // filet
)

private val Sombre = darkColorScheme(
    primary = Color(0xFFE6E8EA),
    onPrimary = Color(0xFF17191B),
    primaryContainer = Color(0xFF26292C),
    onPrimaryContainer = Color(0xFFE6E8EA),
    secondary = Color(0xFF6FB3B5),
    onSecondary = Color(0xFF17191B),
    tertiary = Color(0xFF6FB3B5),
    background = Color(0xFF17191B),
    onBackground = Color(0xFFE6E8EA),
    surface = Color(0xFF17191B),
    onSurface = Color(0xFFE6E8EA),
    surfaceContainer = Color(0xFF17191B),
    surfaceContainerHigh = Color(0xFF17191B),
    surfaceVariant = Color(0xFF26292C),
    onSurfaceVariant = Color(0xFF9BA1A6),
    outline = Color(0xFF6C7277),
    outlineVariant = Color(0xFF2E3236),
)

/** [sombre] : null = suit le téléphone ; sinon choix de l'utilisateur (tiroir, « Apparence »). */
@Composable
fun DiabetCareTheme(sombre: Boolean? = null, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (sombre ?: isSystemInDarkTheme()) Sombre else Clair,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(26.dp),
        ),
        content = content,
    )
}
