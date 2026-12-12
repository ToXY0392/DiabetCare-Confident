package fr.diabetcare.confident.home

import android.Manifest
import android.app.ActivityManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import fr.diabetcare.confident.DiabetCareApp
import fr.diabetcare.confident.chat.FLECHES
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.core.model.GlucoseReading
import fr.diabetcare.confident.feature.cgmbridge.CompanionSensorLink
import fr.diabetcare.confident.veille.RappelRepas
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: LectureRepository,
    private val repas: RepasRepository,
    @ApplicationContext private val contexteApp: Context,
) : ViewModel() {
    val derniere = repository.derniere
    var rappels by mutableStateOf(RappelRepas.actif(contexteApp))
        private set

    fun reglerRappels(actif: Boolean) {
        rappels = actif
        RappelRepas.regler(contexteApp, actif)
        viewModelScope.launch { RappelRepas.planifier(contexteApp, repas) }
    }
}

/**
 * Permission Bluetooth (lecture du G7) puis notifications (rappels, alertes) ; démarre la veille une fois accordée.
 * Renvoie l'état de la permission Bluetooth et l'action pour la demander.
 */
@Composable
fun rememberPermissionCapteur(consentementDonne: Boolean = true): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val app = context.applicationContext as DiabetCareApp
    var accordee by remember { mutableStateOf(CompanionSensorLink.hasConnectPermission(context)) }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accordee = it }
    val demandeNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // Écoute du G7 seulement après consentement.
    LaunchedEffect(accordee, consentementDonne) {
        if (!accordee || !consentementDonne) return@LaunchedEffect
        app.demarrerEcouteCapteur()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val besoin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return (accordee || !besoin) to { demande.launch(Manifest.permission.BLUETOOTH_CONNECT) }
}

@Composable
/** Barre de la maquette : menu à gauche, glycémie au centre, nouvelle conversation à droite. */
fun BarreHaute(lecture: GlucoseReading?, onMenu: () -> Unit, onNouvelle: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onMenu).align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) { Text("≡", style = MaterialTheme.typography.headlineSmall) }
        Box(Modifier.align(Alignment.Center)) { PuceGlycemie(lecture) }
        Box(
            Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onNouvelle).align(Alignment.CenterEnd),
            contentAlignment = Alignment.Center,
        ) { Text("✎", style = MaterialTheme.typography.titleLarge) }
    }
}

/** Glycémie G7 en direct ; « — » tant qu'aucune lecture récente n'est arrivée. */
@Composable
private fun PuceGlycemie(lecture: GlucoseReading?) {
    val fraiche = lecture != null && !lecture.stale
    // Petit battement à chaque nouvelle lecture.
    var battement by remember { mutableStateOf(false) }
    LaunchedEffect(lecture?.timestampEpochMs) {
        battement = true
        kotlinx.coroutines.delay(300)
        battement = false
    }
    val echelle by animateFloatAsState(if (battement) 1.08f else 1f, tween(300), label = "battement")
    val respiration by rememberInfiniteTransition(label = "respire").animateFloat(
        1f, 0.35f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "point",
    )
    Row(
        Modifier
            .scale(echelle)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .alpha(if (fraiche) respiration else 1f)
                .background(
                    if (fraiche) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    CircleShape,
                ),
        )
        Text(
            if (lecture == null) "—" else "${lecture.valueMgDl} ${FLECHES[lecture.trend].orEmpty()}".trim(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (fraiche) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("mg/dL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tiroir de la maquette : nouvelle conversation, capteur, Traitement (PDM), Assistant (rappels, apparence). */
@Composable
fun MenuLateral(
    lecture: GlucoseReading?,
    capteurAutorise: Boolean,
    onAutoriserCapteur: () -> Unit,
    rappels: Boolean,
    onRappels: (Boolean) -> Unit,
    sombre: Boolean,
    onSombre: (Boolean) -> Unit,
    onNouvelleConversation: () -> Unit,
    onReglagesPdm: () -> Unit,
) {
    val connecte = capteurAutorise && lecture != null && !lecture.stale
    ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxHeight().padding(horizontal = 14.dp, vertical = 20.dp)) {
            Ligne("✎", "Nouvelle conversation", onClick = onNouvelleConversation)
            Spacer(Modifier.height(10.dp))
            // Carte capteur.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = !capteurAutorise, onClick = onAutoriserCapteur).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(9.dp).background(
                    if (connecte) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, CircleShape))
                Column {
                    Text("Capteur G7", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        when {
                            !capteurAutorise -> "Toucher pour autoriser le Bluetooth"
                            connecte -> "Dernière valeur il y a ${depuis(lecture!!.timestampEpochMs)}"
                            else -> "En attente · l'app Dexcom doit rester active"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Section("Traitement")
            Ligne("⇄", "Réglages PDM", "Ratio, sensibilité, cible", fin = { Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = onReglagesPdm)
            Section("Assistant")
            Ligne("🔔", "Rappels de repas", "Aux heures où tu manges d'habitude",
                fin = { Switch(checked = rappels, onCheckedChange = onRappels) }, onClick = { onRappels(!rappels) })
            Ligne("☼", "Apparence", fin = { ChoixApparence(sombre, onSombre) })
            Section("Mes données")
            var confirmer by remember { mutableStateOf(false) }
            Ligne("⌫", "Tout effacer", "Retour au premier lancement", onClick = { confirmer = true })
            if (confirmer) {
                val context = LocalContext.current
                AlertDialog(
                    onDismissRequest = { confirmer = false },
                    title = { Text("Tout effacer ?") },
                    text = { Text("Glycémies, repas, réglages PDM, prénom et préférences seront supprimés de ce téléphone. C'est définitif.") },
                    confirmButton = {
                        TextButton(onClick = {
                            // Efface toutes les données de l'app (base chiffrée, clé, préférences) et la ferme.
                            context.getSystemService(ActivityManager::class.java).clearApplicationUserData()
                        }) { Text("Tout effacer", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = { TextButton(onClick = { confirmer = false }) { Text("Annuler") } },
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Usage personnel, non certifié comme dispositif médical. Ton PDM décide de la dose.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

private fun depuis(epochMs: Long): String {
    val min = ((System.currentTimeMillis() - epochMs) / 60_000).coerceAtLeast(0)
    return if (min < 1) "moins d'une minute" else "$min min"
}

@Composable
private fun Section(titre: String) = Text(
    titre, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 6.dp, top = 20.dp, bottom = 4.dp),
)

@Composable
private fun Ligne(
    icone: String,
    titre: String,
    detail: String? = null,
    fin: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(icone, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        fin?.invoke()
    }
}

/** Sélecteur Clair / Sombre en pastilles. */
@Composable
private fun ChoixApparence(sombre: Boolean, onSombre: (Boolean) -> Unit) {
    Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp)) {
        listOf(false to "Clair", true to "Sombre").forEach { (valeur, libelle) ->
            val actif = valeur == sombre
            Text(
                libelle,
                style = MaterialTheme.typography.labelMedium,
                color = if (actif) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape)
                    .background(if (actif) MaterialTheme.colorScheme.background else Color.Transparent)
                    .clickable { onSombre(valeur) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}
