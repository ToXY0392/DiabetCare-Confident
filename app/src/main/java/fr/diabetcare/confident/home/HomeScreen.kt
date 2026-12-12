package fr.diabetcare.confident.home

import android.Manifest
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
import androidx.compose.foundation.layout.fillMaxWidth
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
fun BarreHaute(lecture: GlucoseReading?, onMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) { Text("≡", style = MaterialTheme.typography.headlineSmall) }
        Text(
            "DiabetCare",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        PuceGlycemie(lecture)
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

@Composable
fun MenuLateral(
    lecture: GlucoseReading?,
    capteurAutorise: Boolean,
    onAutoriserCapteur: () -> Unit,
    rappels: Boolean,
    onRappels: (Boolean) -> Unit,
    onNouvelleConversation: () -> Unit,
    onReglagesPdm: () -> Unit,
) {
    ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
            Text(
                "DiabetCare",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 12.dp, bottom = 14.dp),
            )
            NavigationDrawerItem(label = { Text("💬  Nouvelle conversation") }, selected = false, onClick = onNouvelleConversation)
            NavigationDrawerItem(label = { Text("⚙️  Mes réglages PDM") }, selected = false, onClick = onReglagesPdm)
            NavigationDrawerItem(
                label = { Text("🔔  Rappels de repas") },
                badge = { Switch(checked = rappels, onCheckedChange = onRappels) },
                selected = false,
                onClick = { onRappels(!rappels) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            NavigationDrawerItem(
                label = { Text("📡  Capteur G7") },
                badge = {
                    Text(
                        when {
                            !capteurAutorise -> "Autoriser"
                            lecture != null && !lecture.stale -> "connecté"
                            else -> "en attente"
                        },
                        color = if (capteurAutorise && lecture != null && !lecture.stale) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.primary,
                    )
                },
                selected = false,
                onClick = { if (!capteurAutorise) onAutoriserCapteur() },
            )
            if (capteurAutorise && (lecture == null || lecture.stale)) {
                Text(
                    "L'app Dexcom doit rester active : DiabetCare écoute en parallèle, sans rien modifier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "Usage personnel · non certifié dispositif médical",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
