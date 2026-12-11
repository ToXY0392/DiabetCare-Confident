package fr.diabetcare.confident.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.diabetcare.confident.core.data.LectureRepository
import fr.diabetcare.confident.core.data.ParametresPdmRepository
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.veille.RappelRepas
import fr.diabetcare.confident.feature.assistant.Assistant
import fr.diabetcare.confident.feature.assistant.Contexte
import fr.diabetcare.confident.feature.meal.BaseAliments
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class Bulle(val texte: String, val deMoi: Boolean)

@HiltViewModel
class ChatViewModel @Inject constructor(
    aliments: BaseAliments,
    private val parametres: ParametresPdmRepository,
    private val lectures: LectureRepository,
    private val repas: RepasRepository,
    @ApplicationContext private val contexteApp: Context,
) : ViewModel() {
    private val prefs = contexteApp.getSharedPreferences("reglages", Context.MODE_PRIVATE)

    private val assistant = Assistant(
        aliments,
        noterRepas = { aliment, grammes, glucides ->
            viewModelScope.launch {
                repas.noter(aliment.code, grammes, glucides)
                // Les habitudes ont pu changer : on recale le prochain rappel.
                RappelRepas.planifier(contexteApp, repas)
            }
        },
        // Une seule date, écrasée à chaque annonce : rien ne s'accumule.
        noterSport = { prefs.edit().putLong(CLE_SPORT, System.currentTimeMillis()).apply() },
    )

    private fun sportRecent() = System.currentTimeMillis() - prefs.getLong(CLE_SPORT, 0L) < SPORT_RECENT_MS

    private companion object {
        const val CLE_SPORT = "sport_annonce_le"
        const val SPORT_RECENT_MS = 24L * 60 * 60 * 1000
    }

    val bulles = mutableStateListOf(
        Bulle("Salut ! Dis-moi ce que tu as mangé ou bu, je t'aide à t'y retrouver. 🙂", deMoi = false),
    )

    fun envoyer(texte: String) {
        if (texte.isBlank()) return
        bulles += Bulle(texte.trim(), deMoi = true)
        viewModelScope.launch {
            val maintenant = LocalTime.now()
            val contexte = Contexte(
                parametres = parametres.derniers.first(),
                // Glycémie : uniquement une lecture G7 récente, jamais saisie à la main.
                glycemieMgDl = lectures.derniere.first()?.takeUnless { it.stale }?.valueMgDl,
                minuteDuJour = maintenant.hour * 60 + maintenant.minute,
                habitudes = repas.habitudes(),
                sportRecent = sportRecent(),
            )
            bulles += Bulle(assistant.repondre(texte, contexte), deMoi = false)
        }
    }
}

@Composable
fun ChatScreen(vm: ChatViewModel, onFermer: () -> Unit) {
    var saisie by remember { mutableStateOf("") }
    val liste = rememberLazyListState()
    LaunchedEffect(vm.bulles.size) { liste.animateScrollToItem(vm.bulles.lastIndex) }
    val envoyer = {
        vm.envoyer(saisie)
        saisie = ""
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ton assistant", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onFermer) { Text("Fermer") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = liste, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.bulles) { BulleVue(it) }
        }
        Text(
            "Le PDM reste l'unique décisionnaire.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = saisie,
                onValueChange = { saisie = it },
                placeholder = { Text("Ex : un paquet de chips") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { envoyer() }),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = envoyer, enabled = saisie.isNotBlank()) { Text("Envoyer") }
        }
    }
}

@Composable
private fun BulleVue(b: Bulle) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (b.deMoi) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            b.texte,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    if (b.deMoi) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
        )
    }
}
