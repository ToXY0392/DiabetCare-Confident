package fr.diabetcare.confident.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import fr.diabetcare.confident.feature.llm.Comprehension
import fr.diabetcare.confident.feature.llm.MoteurGemma
import fr.diabetcare.confident.feature.meal.BaseAliments
import fr.diabetcare.confident.ui.Bille
import fr.diabetcare.confident.veille.RappelRepas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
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
    private val comprehension: Comprehension,
    moteur: MoteurGemma,
    @ApplicationContext private val contexteApp: Context,
) : ViewModel() {
    private var assistant = nouvelAssistant()

    init {
        // Le modèle met plusieurs secondes à charger : on le fait tout de suite, pas à la première phrase.
        viewModelScope.launch { moteur.prechauffer() }
    }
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
            // Gemma découpe la phrase en aliments (sauf réponse à une question de quantité) ;
            // chiffres et texte viennent de l'assistant déterministe.
            val elements = if (assistant.attendUneQuantite) null
            else comprehension.decouper(texte)?.map { it.nom to it.nombre }
            val reponse = assistant.repondre(texte, contexte, elements)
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

/** Entrées de l'accueil (maquette) : titre, précision, message envoyé. */
private val SUGGESTIONS = listOf(
    Triple("🍪  Grignotage", "un petit creux", "Grignotage"),
    Triple("🍽️  Repas", "je passe à table", "Repas"),
    Triple("🥂  On fait la fête ?", "les bons réflexes", "On fait la fête"),
    Triple("🏃  Je vais au sport", "avant de partir", "Je vais au sport"),
)

@Composable
fun ChatScreen(vm: ChatViewModel, prenom: String?, barreHaute: @Composable () -> Unit) {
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

    // Mode vocal : on parle → réponse lue → réécoute. Taper au clavier ou retoucher le micro l'arrête.
    val context = LocalContext.current
    val voix = rememberVoix()
    var modeVocal by remember { mutableStateOf(false) }
    val ecouter = { modeVocal = true; voix.ecouter { envoyer(it) } }
    val permissionMicro = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) ecouter()
    }
    val onMicro = {
        when {
            voix.ecoute || voix.parle || modeVocal -> { modeVocal = false; voix.arreterEcoute(); voix.arreterLecture() }
            !voix.disponible -> Toast.makeText(
                context, "La dictée hors ligne n'est pas disponible sur ce téléphone.", Toast.LENGTH_LONG,
            ).show()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> ecouter()
            else -> permissionMicro.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(vm.bulles.size) {
        val derniere = vm.bulles.lastOrNull() ?: return@LaunchedEffect
        // Émojis retirés : la voix les lirait en toutes lettres.
        if (modeVocal && !derniere.deMoi) voix.lire(derniere.texte.replace(Regex("""[\p{So}\p{Sk}\x{FE0F}\x{200D}]"""), "")) { envoyer(it) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).drawBehind { halo() }) {
        barreHaute()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.bulles.isEmpty()) {
                Accueil(prenom, onSuggestion = envoyer)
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
        BarreSaisie(
            saisie,
            onChange = { saisie = it; if (modeVocal) onMicro() },
            onEnvoyer = { envoyer(saisie) },
            actif = !vm.reflechit,
            vocal = voix.ecoute || voix.parle || modeVocal,
            onMicro = onMicro,
        )
    }
}

/** Fond vivant de la maquette : halo vert d'eau et bleu, doux, en bas de l'écran. */
private fun DrawScope.halo() {
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFF6CC3C9).copy(alpha = .16f), Color.Transparent),
            center = Offset(size.width * .2f, size.height * .95f),
            radius = size.width * .8f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFF8FB4F0).copy(alpha = .14f), Color.Transparent),
            center = Offset(size.width * .85f, size.height),
            radius = size.width * .7f,
        ),
    )
}

private fun salutation(heure: Int = LocalTime.now().hour) = if (heure in 5..17) "Bonjour" else "Bonsoir"

@Composable
private fun Accueil(prenom: String?, onSuggestion: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Bille()
        Text(
            if (prenom.isNullOrBlank()) "${salutation()}." else "${salutation()}, $prenom.",
            fontSize = 32.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1).sp,
            modifier = Modifier.padding(top = 18.dp, bottom = 22.dp),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SUGGESTIONS.forEach { (titre, detail, message) ->
                Row(
                    Modifier
                        .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .08f), spotColor = Color.Black.copy(alpha = .08f))
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .clickable { onSuggestion(message) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(titre, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    // Comme la maquette : réponse en texte libre, sans bulle ni avatar.
    Row {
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

/** Bilan de la maquette : insuline puis glucides, en grand ; la glycémie est déjà en haut de l'écran. */
@Composable
private fun CarteBilan(bilan: Assistant.Bilan, @Suppress("UNUSED_PARAMETER") glycemie: String?) {
    Column(Modifier.padding(top = 12.dp).fillMaxWidth()) {
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            bilan.insulineU?.let { Chiffre("Insuline repas", "${formaterU(it)} U") }
            Chiffre("Glucides", "${bilan.glucidesG} g")
        }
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
        Text(valeur, fontSize = 28.sp, fontWeight = FontWeight.Medium, letterSpacing = (-.6).sp)
    }
}

@Composable
private fun Reflexion() {
    val transition = rememberInfiniteTransition(label = "points")
    Row {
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
private fun BarreSaisie(
    texte: String,
    onChange: (String) -> Unit,
    onEnvoyer: () -> Unit,
    actif: Boolean,
    vocal: Boolean,
    onMicro: () -> Unit,
) {
    val peutEnvoyer = actif && texte.isNotBlank()
    // Saisie flottante de la maquette : pilule ombrée au-dessus du halo.
    Row(
        Modifier
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .fillMaxWidth()
            .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (texte.isEmpty()) {
                Text("Écris un message", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        if (texte.isBlank()) {
            // Champ vide : micro (mode vocal). En écoute ou en lecture : carré pour arrêter.
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (vocal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onMicro),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (vocal) "■" else "🎙",
                    color = if (vocal) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                )
            }
        } else {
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
}
