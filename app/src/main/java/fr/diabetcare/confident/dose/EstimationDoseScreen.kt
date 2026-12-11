package fr.diabetcare.confident.dose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.data.ParametresPdmRepository
import fr.diabetcare.confident.core.model.GlucoseReading
import fr.diabetcare.confident.core.model.MG_DL_PAR_MMOL_L
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.UniteGlycemie
import fr.diabetcare.confident.feature.dose.CalculateurDose
import fr.diabetcare.confident.feature.dose.DemandeDose
import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.dose.SaisieGlycemie
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class EstimationDoseViewModel @Inject constructor(
    parametres: ParametresPdmRepository,
    lectures: LectureRepository,
) : ViewModel() {
    val parametres = parametres.derniers
    val lecture = lectures.derniere
}

/** Estimation indicative d'un bolus. Rien n'est envoyé à la pompe : le PDM reste l'unique décisionnaire. */
@Composable
fun EstimationDoseScreen(vm: EstimationDoseViewModel, onParametresPdm: () -> Unit, onFermer: () -> Unit) {
    val parametres by vm.parametres.collectAsState(initial = null)
    val lecture by vm.lecture.collectAsState(initial = null)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Estimer un bolus", style = MaterialTheme.typography.headlineSmall)
        val p = parametres
        if (p == null) {
            Text("Renseignez d'abord les paramètres de votre PDM.")
            Button(onClick = onParametresPdm) { Text("Paramètres du PDM") }
        } else {
            Formulaire(p, lecture)
        }
        Text(CalculateurDose.AVERTISSEMENT, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = onFermer, modifier = Modifier.fillMaxWidth()) { Text("Retour") }
    }
}

@Composable
private fun Formulaire(p: ParametresPdm, lecture: GlucoseReading?) {
    val mmol = p.unite == UniteGlycemie.MMOL_L
    val lectureRecente = lecture?.takeUnless { it.stale }
    var glucides by remember { mutableStateOf("") }
    var glycemie by remember(lectureRecente) {
        mutableStateOf(lectureRecente?.let { afficherGlycemie(it.valueMgDl, mmol) }.orEmpty())
    }
    var bolusRecent by remember { mutableStateOf(false) }
    var resultat by remember { mutableStateOf<ResultatDose?>(null) }
    var erreur by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = glucides,
        onValueChange = { glucides = it; resultat = null },
        label = { Text("Glucides du repas (g)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = glycemie,
        onValueChange = { glycemie = it; resultat = null },
        label = { Text("Glycémie actuelle (${if (mmol) "mmol/L" else "mg/dL"}), facultatif") },
        supportingText = {
            Text(if (lectureRecente != null) "Pré-remplie depuis le capteur." else "Pas de lecture récente du capteur.")
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = bolusRecent, onCheckedChange = { bolusRecent = it; resultat = null })
        Text("J'ai fait un bolus dans les ${formater(p.dureeActionInsulineHeures)} dernières heures.")
    }
    Button(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val g = nombre(glucides)
            val gly = glycemie.takeIf { it.isNotBlank() }?.let(::nombre)
            val controle = gly?.let { SaisieGlycemie.verifier(it, mmol) }
            erreur = when {
                g == null || g < 0 -> "Indiquez les glucides (0 si aucun repas)."
                glycemie.isNotBlank() && gly == null -> "Glycémie illisible."
                controle is SaisieGlycemie.Resultat.Refus -> controle.message
                else -> null
            }
            resultat = if (erreur == null) {
                val mgDl = (controle as? SaisieGlycemie.Resultat.Ok)?.mgDl
                val maintenant = LocalTime.now()
                CalculateurDose.estimer(p, DemandeDose(g!!, mgDl, maintenant.hour * 60 + maintenant.minute, bolusRecent))
            } else {
                null
            }
        },
    ) { Text("Estimer") }

    erreur?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    resultat?.let { Resultat(it, mmol) }
}

@Composable
private fun Resultat(r: ResultatDose, mmol: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (r) {
                is ResultatDose.Hypo -> {
                    Text("Aucune dose proposée", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Glycémie à ${afficherGlycemie(r.glycemieMgDl, mmol)} ${if (mmol) "mmol/L" else "mg/dL"} : " +
                            "traitez d'abord l'hypoglycémie " +
                            "selon votre protocole.",
                    )
                }
                is ResultatDose.Estimation -> {
                    Text("Estimation : ${formater(r.totalU)} U", style = MaterialTheme.typography.titleLarge)
                    Text("Repas : ${formater(r.doseRepasU)} U")
                    Text("Correction : ${formater(r.correctionU)} U")
                    r.sansCorrection?.let { Text(it.message) }
                    if (r.plafonneAuBolusMax) Text("Plafonnée à votre bolus maximum.")
                    Text("Arrondie vers le bas au 0,05 U. Comparez avec le calcul de votre PDM.")
                }
            }
        }
    }
}

private fun nombre(texte: String) = texte.trim().replace(',', '.').toDoubleOrNull()

/** Nombre seul, dans l'unité de l'utilisateur (une décimale en mmol/L). */
private fun afficherGlycemie(mgDl: Int, mmol: Boolean) =
    if (mmol) formater((mgDl / MG_DL_PAR_MMOL_L * 10).roundToInt() / 10.0) else mgDl.toString()

/** Virgule française, deux décimales au plus, sans zéros inutiles. */
private fun formater(v: Double): String {
    val arrondi = (v * 100).roundToInt() / 100.0
    return if (arrondi % 1.0 == 0.0) arrondi.toInt().toString() else arrondi.toString().replace('.', ',')
}
