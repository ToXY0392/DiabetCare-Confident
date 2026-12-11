package fr.diabetcare.confident.feature.pdmscan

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
import androidx.compose.material3.Checkbox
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
 * Saisie et validation des réglages Omnipod 5. Chaque champ peut être photographié sur le PDM
 * ou tapé à la main ; l'enregistrement exige que l'utilisateur confirme avoir tout relu.
 */
@Composable
fun ParametresPdmScreen(
    initial: ParametresPdm?,
    onValider: (ParametresPdm) -> Unit,
    onAnnuler: () -> Unit,
) {
    val formulaire = remember(initial) { FormulairePdm(initial) }
    var champEnScan by remember { mutableStateOf<Champ?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var erreurs by remember { mutableStateOf(emptyList<String>()) }
    var relu by remember { mutableStateOf(false) }

    champEnScan?.let { champ ->
        return ScanOcrScreen(
            consigne = champ.consigneScan,
            onTexte = { texte ->
                message = if (formulaire.appliquerScan(champ, texte)) {
                    "${champ.titre} : valeurs lues. Comparez-les une à une avec le PDM."
                } else {
                    "${champ.titre} : rien de reconnu. Réessayez ou saisissez à la main."
                }
                relu = false
                champEnScan = null
            },
            onAnnuler = { champEnScan = null },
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
                    onClick = { formulaire.changerUnite(u); relu = false },
                    label = { Text(if (u == UniteGlycemie.MG_DL) "mg/dL" else "mmol/L") },
                )
            }
        }

        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Champ.entries.forEach { champ ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(titre(champ, formulaire.unite), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { champEnScan = champ }) { Text("Scanner") }
                }
                if (champ.parSegment) {
                    Segments(formulaire, champ) { relu = false }
                } else {
                    val valeur = if (champ == Champ.DUREE_ACTION) formulaire.dureeAction else formulaire.bolusMax
                    ChampNombre(valeur, champ.titre, Modifier.fillMaxWidth()) {
                        if (champ == Champ.DUREE_ACTION) formulaire.dureeAction = it else formulaire.bolusMax = it
                        relu = false
                    }
                }
            }
        }

        if (erreurs.isNotEmpty()) {
            erreurs.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = relu, onCheckedChange = { relu = it })
            Text("J'ai comparé chaque valeur à l'écran de mon PDM.")
        }
        Button(
            enabled = relu,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                when (val r = formulaire.versParametres(System.currentTimeMillis())) {
                    is FormulairePdm.Result.Ok -> onValider(r.parametres)
                    is FormulairePdm.Result.Erreurs -> erreurs = r.messages
                }
            },
        ) { Text("Valider et enregistrer") }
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
