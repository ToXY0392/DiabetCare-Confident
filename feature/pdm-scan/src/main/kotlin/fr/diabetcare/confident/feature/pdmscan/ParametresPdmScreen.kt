package fr.diabetcare.confident.feature.pdmscan

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.UniteGlycemie

/**
 * Réglages Omnipod 5 servant aux conseils de l'assistant. Chaque champ peut être photographié sur le PDM
 * ou tapé à la main.
 */
@Composable
fun ParametresPdmScreen(
    initial: ParametresPdm?,
    onValider: (ParametresPdm) -> Unit,
    onAnnuler: () -> Unit,
) {
    val formulaire = remember(initial) { FormulairePdm(initial) }
    var scan by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var erreurs by remember { mutableStateOf(emptyList<String>()) }
    val enregistrer = {
        when (val r = formulaire.versParametres(System.currentTimeMillis())) {
            is FormulairePdm.Result.Ok -> onValider(r.parametres)
            is FormulairePdm.Result.Erreurs -> erreurs = r.messages
        }
    }

    // Retour : quitte le scan s'il est ouvert, sinon enregistre la saisie au lieu de la perdre.
    BackHandler { if (scan) scan = false else enregistrer() }

    if (scan) {
        return ScanOcrScreen(
            consigne = "Sur le PDM : Réglages > Bolus. Toutes les valeurs doivent être visibles.",
            onTexte = { texte ->
                val lus = formulaire.appliquerEcranBolus(texte)
                message = if (lus.isEmpty()) {
                    "Rien de reconnu. Réessayez ou saisissez à la main."
                } else {
                    "Lu : ${lus.joinToString { it.titre }}. Vérifiez avant d'enregistrer."
                }
                scan = false
            },
            onAnnuler = { scan = false },
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Paramètres du PDM", style = MaterialTheme.typography.headlineSmall)
        Text("Recopiez les réglages de votre Omnipod 5. Le PDM reste l'unique décisionnaire.")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Unité de glycémie")
            UniteGlycemie.entries.forEach { u ->
                FilterChip(
                    selected = formulaire.unite == u,
                    onClick = { formulaire.changerUnite(u) },
                    label = { Text(if (u == UniteGlycemie.MG_DL) "mg/dL" else "mmol/L") },
                )
            }
        }

        Button(onClick = { scan = true }, modifier = Modifier.fillMaxWidth()) { Text("Photographier l'écran Bolus du PDM") }

        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Champ.entries.forEach { champ ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(titre(champ, formulaire.unite), style = MaterialTheme.typography.titleMedium)
                if (champ.parSegment) {
                    Segments(formulaire, champ) {}
                } else {
                    val valeur = if (champ == Champ.DUREE_ACTION) formulaire.dureeAction else formulaire.bolusMax
                    ChampNombre(valeur, champ.titre, Modifier.fillMaxWidth()) {
                        if (champ == Champ.DUREE_ACTION) formulaire.dureeAction = it else formulaire.bolusMax = it
                    }
                }
            }
        }

        if (erreurs.isNotEmpty()) {
            erreurs.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { enregistrer() },
        ) { Text("Enregistrer") }
        OutlinedButton(onClick = onAnnuler, modifier = Modifier.fillMaxWidth()) { Text("Annuler") }
    }
}

@Composable
private fun Segments(formulaire: FormulairePdm, champ: Champ, onModifie: () -> Unit) {
    val lignes = formulaire.segments.getValue(champ)
    lignes.forEachIndexed { i, ligne ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = ligne.heure,
                onValueChange = { ligne.heure = it; onModifie() },
                label = { Text("Début") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            ChampNombre(ligne.valeur, "Valeur", Modifier.weight(1f)) { ligne.valeur = it; onModifie() }
            if (lignes.size > 1) {
                TextButton(onClick = { lignes.removeAt(i); onModifie() }) { Text("Retirer") }
            }
        }
    }
    TextButton(onClick = { lignes.add(LigneSegment("", "")); onModifie() }) { Text("Ajouter un segment horaire") }
}

@Composable
private fun ChampNombre(valeur: String, label: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = valeur,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun titre(champ: Champ, unite: UniteGlycemie): String {
    if (!champ.glycemie) return champ.titre
    return "${champ.titre} (${if (unite == UniteGlycemie.MG_DL) "mg/dL" else "mmol/L"})"
}
