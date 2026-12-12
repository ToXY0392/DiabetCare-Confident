package fr.diabetcare.confident.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.diabetcare.confident.chat.FLECHES
import fr.diabetcare.confident.core.model.GlucoseReading
import fr.diabetcare.confident.ui.Bille

/**
 * Premier lancement, comme la maquette : bienvenue → 3 textes à lire jusqu'en bas (vouvoiement)
 * → prénom → capteur → réglages PDM. Le « tu » commence au prénom.
 */
@Composable
fun PremierLancement(
    lecture: GlucoseReading?,
    capteurAutorise: Boolean,
    onAutoriserCapteur: () -> Unit,
    onConsentement: () -> Unit,
    onPrenom: (String) -> Unit,
    onTerminer: (reglerPdm: Boolean) -> Unit,
) {
    var etape by rememberSaveable { mutableIntStateOf(0) }
    var prenom by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 24.dp)) {
        Points(etape, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(26.dp))
        AnimatedContent(
            targetState = etape,
            transitionSpec = { (fadeIn() + slideInHorizontally { it / 12 }) togetherWith fadeOut() },
            label = "etape",
            modifier = Modifier.weight(1f),
        ) { e ->
            Column(Modifier.fillMaxSize()) {
                when (e) {
                    0 -> Bienvenue { etape = 1 }
                    1 -> Textes { onConsentement(); etape = 2 }
                    2 -> Prenom(prenom, { prenom = it }) { onPrenom(prenom); etape = 3 }
                    3 -> Capteur(prenom.trim().replaceFirstChar { it.uppercase() }, lecture, capteurAutorise, onAutoriserCapteur) { etape = 4 }
                    else -> ReglagesPdm(onTerminer)
                }
            }
        }
    }
}

/** Cinq points d'étape ; cachés sur l'écran de bienvenue. */
@Composable
private fun Points(etape: Int, modifier: Modifier) {
    Row(modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (etape == 0) return@Row
        repeat(5) { k ->
            Box(
                Modifier.height(6.dp).width(if (k == etape) 18.dp else 6.dp).background(
                    if (k == etape) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape,
                ),
            )
        }
    }
}

@Composable
private fun Suivant(texte: String, actif: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = actif,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = .3f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary),
    ) { Text(texte, fontSize = 15.5.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun Titre(texte: String) =
    Text(texte, fontSize = 28.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.6).sp, lineHeight = 32.sp)

@Composable
private fun Chapo(texte: String) =
    Text(texte, fontSize = 15.5.sp, lineHeight = 23.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 22.dp))

@Composable
private fun ColumnScope.Bienvenue(onCommencer: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(.6f))
        Bille(taille = 132.dp)
        Spacer(Modifier.height(40.dp))
        Text("DiabetCare Confident", fontSize = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.9).sp, maxLines = 1)
        Text("Vivre avec son diabète, simplement.", fontSize = 16.sp, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.weight(1f))
    }
    Suivant("Commencer", onClick = onCommencer)
}

/** Les trois textes l'un après l'autre ; « J'accepte » s'active une fois le texte lu jusqu'en bas. */
@Composable
private fun ColumnScope.Textes(onToutAccepte: () -> Unit) {
    var i by rememberSaveable { mutableIntStateOf(0) }
    val texte = TEXTES_LEGAUX[i]
    val defilement = remember(i) { androidx.compose.foundation.ScrollState(0) }
    var lu by remember(i) { mutableStateOf(false) }
    LaunchedEffect(defilement.value, defilement.maxValue) {
        if (defilement.value >= defilement.maxValue - 8) lu = true
    }
    Text("${i + 1} sur ${TEXTES_LEGAUX.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp))
    Titre(texte.titre)
    Column(Modifier.weight(1f).padding(top = 14.dp, bottom = 16.dp).verticalScroll(defilement)) {
        texte.lignes.forEachIndexed { k, l ->
            if (l.startsWith("## ")) {
                Text(l.removePrefix("## "), fontSize = 15.5.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = if (k == 0) 0.dp else 20.dp, bottom = 6.dp))
            } else {
                Text(l, fontSize = 15.sp, lineHeight = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp))
            }
        }
    }
    Suivant(if (lu) "J'accepte" else "Faites défiler pour continuer", actif = lu) {
        if (i < TEXTES_LEGAUX.lastIndex) i++ else onToutAccepte()
    }
}

@Composable
private fun ColumnScope.Prenom(valeur: String, onValeur: (String) -> Unit, onContinuer: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val ok = valeur.isNotBlank()
    Titre("Comment tu t'appelles ?")
    Chapo("Juste ton prénom, pour qu'on se parle normalement.")
    TextField(
        value = valeur,
        onValueChange = { if (it.length <= 30) onValeur(it) },
        placeholder = { Text("Ton prénom", fontSize = 24.sp) },
        textStyle = MaterialTheme.typography.headlineSmall,
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (ok) onContinuer() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    Spacer(Modifier.weight(1f))
    Suivant("Continuer", actif = ok, onClick = onContinuer)
}

@Composable
private fun ColumnScope.Capteur(
    prenom: String,
    lecture: GlucoseReading?,
    autorise: Boolean,
    onAutoriser: () -> Unit,
    onContinuer: () -> Unit,
) {
    val trouve = autorise && lecture != null && !lecture.stale
    Text("Enchanté, $prenom.", fontSize = 15.5.sp, fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 6.dp))
    Titre("Ton capteur")
    Text("Je lis ta glycémie directement sur ton capteur, en Bluetooth. Android va te demander l'autorisation.",
        fontSize = 15.5.sp, lineHeight = 23.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 12.dp))
    Text("Compatible pour l'instant avec le Dexcom G7 uniquement.", fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 18.dp))
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(10.dp).background(
            if (trouve) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, CircleShape))
        Column {
            Text(
                when {
                    !autorise -> "Bluetooth pas encore autorisé"
                    trouve -> "Capteur trouvé · ${lecture!!.valueMgDl} ${FLECHES[lecture.trend].orEmpty()} mg/dL"
                    else -> "Recherche du capteur…"
                },
                fontSize = 15.sp, fontWeight = FontWeight.Medium,
            )
            Text(
                when {
                    !autorise -> "Touche « Autoriser » ci-dessous"
                    trouve -> "Les valeurs arrivent toutes les 5 minutes"
                    else -> "Garde ton téléphone près de toi ; l'app Dexcom reste active"
                },
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.weight(1f))
    if (autorise) Suivant("Continuer", onClick = onContinuer)
    else {
        Suivant("Autoriser", onClick = onAutoriser)
        TextButton(onClick = onContinuer, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
            Text("Plus tard", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ColumnScope.ReglagesPdm(onTerminer: (reglerPdm: Boolean) -> Unit) {
    Titre("Tes réglages PDM")
    Chapo("Ratio, sensibilité, cible : les mêmes que dans ton PDM. Je m'en sers pour mes calculs.")
    Spacer(Modifier.weight(1f))
    Suivant("Photographier ou saisir mes réglages") { onTerminer(true) }
    TextButton(onClick = { onTerminer(false) }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
        Text("Plus tard", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
