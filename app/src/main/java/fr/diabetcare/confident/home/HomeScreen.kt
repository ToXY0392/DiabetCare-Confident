package fr.diabetcare.confident.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.diabetcare.confident.DiabetCareApp
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.model.GlucoseReading
import fr.diabetcare.confident.feature.cgmbridge.CompanionSensorLink
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(repository: LectureRepository) : ViewModel() {
    val derniere = repository.derniere
}

private val FLECHES = mapOf(
    "UP" to "↑", "UP_RIGHT" to "↗", "FLAT" to "→", "DOWN_RIGHT" to "↘", "DOWN" to "↓",
)

@Composable
fun HomeScreen(vm: HomeViewModel, onParametresPdm: () -> Unit, onEstimerDose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as DiabetCareApp
    var permission by remember { mutableStateOf(CompanionSensorLink.hasConnectPermission(context)) }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    LaunchedEffect(permission) { if (permission) app.demarrerEcouteCapteur() }

    val lecture by vm.derniere.collectAsState(initial = null)

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!permission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Text("Pour lire votre capteur G7, l'app a besoin d'accéder aux appareils Bluetooth déjà appairés.")
            Button(onClick = { demande.launch(Manifest.permission.BLUETOOTH_CONNECT) }) { Text("Autoriser") }
        } else {
            LectureCourante(lecture)
        }
        Button(onClick = onEstimerDose) { Text("Estimer un bolus") }
        OutlinedButton(onClick = onParametresPdm) { Text("Paramètres du PDM") }
    }
}

@Composable
private fun LectureCourante(lecture: GlucoseReading?) {
    if (lecture == null) {
        Text("En attente du capteur…", style = MaterialTheme.typography.titleMedium)
        Text("L'app Dexcom doit rester active : DiabetCare écoute en parallèle, sans rien modifier.")
        return
    }
    Text(
        "${lecture.valueMgDl} mg/dL ${FLECHES[lecture.trend].orEmpty()}",
        style = MaterialTheme.typography.displayMedium,
    )
    val heure = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(lecture.timestampEpochMs))
    Text(if (lecture.stale) "Dernière lecture à $heure — ancienne" else "Lecture de $heure")
}
