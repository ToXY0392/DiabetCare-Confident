package fr.diabetcare.confident.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val AVERTISSEMENTS = listOf(
    "Application à usage personnel, non certifiée comme dispositif médical.",
    "Les estimations sont indicatives : le PDM reste l'unique décisionnaire.",
    "Toute valeur lue par la caméra doit être vérifiée par vous avant usage.",
    "En cas de doute, d'hypo ou d'hyperglycémie sévère : suivez votre protocole et contactez votre équipe soignante.",
    "Vos données restent sur ce téléphone, chiffrées. Aucun envoi réseau.",
)

@Composable
fun OnboardingScreen(onAccepter: () -> Unit) {
    var etape by rememberSaveable { mutableIntStateOf(0) }
    var coche by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (etape) {
            0 -> {
                Text("Bienvenue", style = MaterialTheme.typography.headlineMedium)
                Text("DiabetCare Confident vous accompagne au quotidien, calmement, sans rien envoyer hors de votre téléphone.")
                Button(onClick = { etape = 1 }) { Text("Continuer") }
            }
            1 -> {
                Text("Avant de commencer", style = MaterialTheme.typography.headlineMedium)
                AVERTISSEMENTS.forEach { Text("• $it") }
                Button(onClick = { etape = 2 }) { Text("J'ai lu") }
            }
            else -> {
                Text("Votre accord", style = MaterialTheme.typography.headlineMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = coche, onCheckedChange = { coche = it })
                    Text("J'ai compris que le PDM reste l'unique décisionnaire et j'accepte ces conditions.")
                }
                Button(onClick = onAccepter, enabled = coche) { Text("Accepter") }
            }
        }
    }
}
