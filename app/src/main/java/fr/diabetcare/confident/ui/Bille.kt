package fr.diabetcare.confident.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Teintes = listOf(Color(0xFF6CC3C9), Color(0xFF8FB4F0), Color(0xFFA7DFC2), Color(0xFF6CC3C9))

/** La bille de l'assistant (marque de la maquette) : dégradé circulaire, respire doucement. */
@Composable
fun Bille(modifier: Modifier = Modifier, taille: Dp = 44.dp) {
    val t = rememberInfiniteTransition(label = "bille")
    val echelle by t.animateFloat(1f, 1.08f, infiniteRepeatable(tween(2250), RepeatMode.Reverse), label = "echelle")
    val angle by t.animateFloat(0f, 8f, infiniteRepeatable(tween(2250), RepeatMode.Reverse), label = "angle")
    Canvas(modifier.size(taille).scale(echelle).rotate(angle)) {
        // Dégradés superposés, sans point de jonction (le dégradé circulaire laissait une couture).
        drawCircle(Brush.linearGradient(listOf(Teintes[2], Teintes[0], Teintes[1]), start = Offset.Zero, end = Offset(size.width, size.height)))
        drawCircle(
            Brush.radialGradient(
                listOf(Teintes[1].copy(alpha = .7f), Teintes[1].copy(alpha = 0f)),
                center = Offset(size.width * .25f, size.height * .85f),
                radius = size.width * .6f,
            ),
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, Color.White.copy(alpha = 0f)),
                center = Offset(size.width * .32f, size.height * .30f),
                radius = size.width * .4f,
            ),
        )
    }
}
