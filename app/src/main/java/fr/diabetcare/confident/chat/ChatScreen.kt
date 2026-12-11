package fr.diabetcare.confident.chat

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.data.ParametresPdmRepository
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.feature.assistant.Assistant
import fr.diabetcare.confident.feature.assistant.Contexte
import fr.diabetcare.confident.feature.meal.BaseAliments
import fr.diabetcare.confident.veille.RappelRepas
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class Bulle(
    val id: Long,
    val texte: String,
    val deMoi: Boolean,
    /** Carte de calcul sous la réponse. */
    val bilan: Assistant.Bilan? = null,
    /** Glycémie G7 au moment du calcul, pour la carte (« 140 → »). */
    val glycemie: String? = null,
    /** Libellé du bouton « oui » quand l'assistant propose une portion. */
    val reponseRapide: String? = null,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val aliments: BaseAliments,
    private val parametres: ParametresPdmRepository,
    private val lectures: LectureRepository,
    private val repas: RepasRepository,
    @ApplicationContext private val contexteApp: Context,
) : ViewModel() {
    private var assistant = nouvelAssistant()
    private var prochainId = 0L

    /** Conversation du moment seulement : rien n'est affiché d'une ouverture à l'autre (pas de journal). */
    val bulles = mutableStateListOf<Bulle>()

    /** Réponses dont l'écriture progressive est terminée : on ne la rejoue pas en revenant dessus. */
    val ecrites = mutableStateListOf<Long>()

    var reflechit by mutableStateOf(false)
        private set

    private fun nouvelAssistant() = Assistant(
        aliments,
        noterRepas = { aliment, grammes, glucides ->
            viewModelScope.launch {
                repas.noter(aliment.code, grammes, glucides)
                // Les habitudes ont pu changer : on recale le prochain rappel.
                RappelRepas.planifier(contexteApp, repas)
            }
        },
    )

    fun nouvelleConversation() {
        bulles.clear()
        ecrites.clear()
        assistant = nouvelAssistant()
    }

    fun envoyer(texte: String) {
        if (texte.isBlank() || reflechit) return
        bulles += Bulle(prochainId++, texte.trim(), deMoi = true)
        viewModelScope.launch {
            reflechit = true
            val maintenant = LocalTime.now()
            // Glycémie : uniquement une lecture G7 récente, jamais saisie à la main.
            val lecture = lectures.derniere.first()?.takeUnless { it.stale }
            val contexte = Contexte(
                parametres = parametres.derniers.first(),
                glycemieMgDl = lecture?.valueMgDl,
                minuteDuJour = maintenant.hour * 60 + maintenant.minute,
                habitudes = repas.habitudes(),
            )
            val reponse = assistant.repondre(texte, contexte)
            delay(PAUSE_REFLEXION_MS)
            bulles += Bulle(
                prochainId++,
                reponse,
                deMoi = false,
                bilan = assistant.dernierBilan,
                glycemie = lecture?.let { "${it.valueMgDl} ${FLECHES[it.trend].orEmpty()}".trim() },
                reponseRapide = assistant.reponseRapide,
            )
            reflechit = false
        }
    }

    fun ecrite(id: Long) {
        if (id !in ecrites) ecrites += id
    }

    private companion object {
        const val PAUSE_REFLEXION_MS = 650L
    }
}

val FLECHES = mapOf("UP" to "↑", "UP_RIGHT" to "↗", "FLAT" to "→", "DOWN_RIGHT" to "↘", "DOWN" to "↓")

private val SUGGESTIONS = listOf(
    Triple("🍟 Paquet de chips", "je calcule les glucides", "je viens de m'envoyer un paquet de chips"),
    Triple("🎉 On fait la fête ?", "les bons réflexes", "on fait la fête ce soir"),
    Triple("🔁 Comme d'hab", "ton repas habituel", "comme d'hab"),
    Triple("⚽ Je vais au sport", "le bon réflexe PDM", "je vais au sport"),
)

@Composable
fun ChatScreen(vm: ChatViewModel, barreHaute: @Composable () -> Unit) {
    var saisie by remember { mutableStateOf("") }
    val liste = rememberLazyListState()
    LaunchedEffect(vm.bulles.size, vm.reflechit) {
        val total = vm.bulles.size + if (vm.reflechit) 1 else 0
        if (total > 0) liste.animateScrollToItem(total - 1)
    }
    val envoyer = { texte: String ->
        vm.envoyer(texte)
        saisie = ""
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        barreHaute()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.bulles.isEmpty()) {
                Accueil(onSuggestion = envoyer)
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    state = liste,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item { Spacer(Modifier.height(4.dp)) }
                    items(vm.bulles, key = { it.id }) { b ->
                        if (b.deMoi) MessageMoi(b.texte)
                        else MessageAssistant(
                            b,
                            dejaEcrite = b.id in vm.ecrites,
                            onEcrite = { vm.ecrite(b.id) },
                            onReponseRapide = { envoyer("oui") },
                            derniere = b.id == vm.bulles.last().id,
                        )
                    }
                    if (vm.reflechit) item { Reflexion() }
                    item { Spacer(Modifier.height(4.dp)) }
                }
            }
        }
        BarreSaisie(saisie, onChange = { saisie = it }, onEnvoyer = { envoyer(saisie) }, actif = !vm.reflechit)
        Text(
            "Le PDM reste l'unique décisionnaire.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun Accueil(onSuggestion: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Salut 👋", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Qu'est-ce qui te ferait plaisir ?",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
        )
        SUGGESTIONS.chunked(2).forEach { ligne ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ligne.forEach { (titre, detail, message) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                            .clickable { onSuggestion(message) }
                            .padding(12.dp),
                    ) {
                        Text(titre, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageMoi(texte: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            texte,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .widthIn(max = 290.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun Avatar() {
    Box(
        Modifier.size(26.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("✦", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp) }
}

/** Chiffres clés en gras : « 77 g de glucides », « 6,4 U », « 150 g », « 33 cl ». */
private val CHIFFRES = Regex("""\d+(?:,\d+)?\s?(?:g de glucides|U\b|g\b|cl\b)""")

private fun enGras(texte: String) = buildAnnotatedString {
    var i = 0
    CHIFFRES.findAll(texte).forEach { m ->
        append(texte.substring(i, m.range.first))
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(m.value) }
        i = m.range.last + 1
    }
    append(texte.substring(i))
}

@Composable
private fun MessageAssistant(
    b: Bulle,
    dejaEcrite: Boolean,
    onEcrite: () -> Unit,
    onReponseRapide: () -> Unit,
    derniere: Boolean,
) {
    // Écriture progressive, comme une IA qui répond ; une seule fois par message.
    var visibles by remember(b.id) { mutableIntStateOf(if (dejaEcrite) b.texte.length else 0) }
    LaunchedEffect(b.id) {
        while (visibles < b.texte.length) {
            visibles = (visibles + 3).coerceAtMost(b.texte.length)
            delay(14)
        }
        onEcrite()
    }
    val fini = visibles >= b.texte.length
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 2.dp)) { Avatar() }
        Column {
            Text(enGras(b.texte.take(visibles)), style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp))
            AnimatedVisibility(fini && b.bilan != null, enter = fadeIn() + slideInVertically { it / 3 }) {
                b.bilan?.let { CarteBilan(it, b.glycemie) }
            }
            AnimatedVisibility(fini && derniere && b.reponseRapide != null, enter = fadeIn()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clip(CircleShape)
                        .clickable(onClick = onReponseRapide),
                ) {
                    Text(
                        b.reponseRapide.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CarteBilan(bilan: Assistant.Bilan, glycemie: String?) {
    Row(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Chiffre("Glucides", "${bilan.glucidesG} g")
        bilan.insulineU?.let { Chiffre("Insuline repas", "${formaterU(it)} U") }
        glycemie?.let { Chiffre("Glycémie", it) }
    }
}

private fun formaterU(u: Double): String {
    val arrondi = (u * 100).roundToInt() / 100.0
    return if (arrondi % 1.0 == 0.0) arrondi.toInt().toString() else arrondi.toString().replace('.', ',')
}

@Composable
private fun Chiffre(libelle: String, valeur: String) {
    Column {
        Text(libelle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valeur, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Reflexion() {
    val transition = rememberInfiniteTransition(label = "points")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar()
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { i ->
                val haut by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        keyframes {
                            durationMillis = 1000
                            0f at (i * 150)
                            -4f at (i * 150 + 150)
                            0f at (i * 150 + 300)
                        },
                    ),
                    label = "point$i",
                )
                Box(
                    Modifier
                        .offset(y = haut.dp)
                        .size(7.dp)
                        .alpha(0.6f)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun BarreSaisie(texte: String, onChange: (String) -> Unit, onEnvoyer: () -> Unit, actif: Boolean) {
    val peutEnvoyer = actif && texte.isNotBlank()
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (texte.isEmpty()) {
                Text("Écris-moi…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = texte,
                onValueChange = onChange,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = MaterialTheme.typography.bodyLarge.fontSize),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (peutEnvoyer) onEnvoyer() }),
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .alpha(if (peutEnvoyer) 1f else 0.35f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(enabled = peutEnvoyer, onClick = onEnvoyer),
            contentAlignment = Alignment.Center,
        ) { Text("➤", color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp) }
    }
}
