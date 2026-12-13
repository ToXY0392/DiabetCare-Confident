package fr.diabetcare.confident

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import fr.diabetcare.confident.chat.ChatViewModel
import fr.diabetcare.confident.home.BarreHaute
import fr.diabetcare.confident.home.HomeViewModel
import fr.diabetcare.confident.home.MenuLateral
import fr.diabetcare.confident.home.rememberPermissionCapteur
import fr.diabetcare.confident.ui.Apparence
import fr.diabetcare.confident.ui.DiabetCareTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import fr.diabetcare.confident.chat.ChatScreen
import fr.diabetcare.confident.feature.pdmscan.ParametresPdmScreen
import fr.diabetcare.confident.onboarding.EtatConsentement
import fr.diabetcare.confident.onboarding.PremierLancement
import fr.diabetcare.confident.onboarding.OnboardingViewModel
import fr.diabetcare.confident.pdm.ParametresPdmViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Icônes de barre d'état sombres sur fond clair, claires sur fond sombre.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // Apparence choisie dans le tiroir ; sinon suit le téléphone.
            var choixSombre by remember { mutableStateOf(Apparence.lire(this)) }
            val sombre = choixSombre ?: isSystemInDarkTheme()
            val reglerSombre = { s: Boolean -> choixSombre = s; Apparence.ecrire(this, s) }
            DiabetCareTheme(sombre) {
                // safeDrawingPadding : rien sous la barre d'état, la barre de navigation ni le clavier.
                Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding()) {
                    val vm: OnboardingViewModel = hiltViewModel()
                    val etat by vm.etat.collectAsState()
                    var reglages by rememberSaveable { mutableStateOf(false) }
                    // Le consentement est enregistré au milieu du premier lancement : on garde l'intro jusqu'au bout.
                    var intro by rememberSaveable { mutableStateOf(false) }
                    if (etat == EtatConsentement.REQUIS) intro = true
                    when {
                        etat == EtatConsentement.CHARGEMENT -> Unit
                        intro -> Intro(vm, onTerminer = { reglerPdm -> intro = false; reglages = reglerPdm })
                        reglages -> EcranParametresPdm(onFermer = { reglages = false })
                        else -> {
                            val prenom by vm.prenom.collectAsState()
                            Conversation(prenom, sombre, reglerSombre, onReglagesPdm = { reglages = true })
                        }
                    }
                } }
            }
        }
    }
}

/** L'app, c'est la conversation : menu latéral pour le reste, comme les assistants IA. */
@Composable
private fun Conversation(prenom: String?, sombre: Boolean, onSombre: (Boolean) -> Unit, onReglagesPdm: () -> Unit, home: HomeViewModel = hiltViewModel(), chat: ChatViewModel = hiltViewModel()) {
    val tiroir = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val lecture by home.derniere.collectAsState(initial = null)
    val (capteurAutorise, autoriserCapteur) = rememberPermissionCapteur()
    val fermer = { scope.launch { tiroir.close() } }
    BackHandler(enabled = tiroir.isOpen) { fermer() }
    ModalNavigationDrawer(
        drawerState = tiroir,
        drawerContent = {
            MenuLateral(
                lecture = lecture,
                capteurAutorise = capteurAutorise,
                onAutoriserCapteur = autoriserCapteur,
                rappels = home.rappels,
                onRappels = home::reglerRappels,
                sombre = sombre,
                onSombre = onSombre,
                onNouvelleConversation = { chat.nouvelleConversation(); fermer() },
                onReglagesPdm = { fermer(); onReglagesPdm() },
            )
        },
    ) {
        ChatScreen(chat, prenom) {
            BarreHaute(lecture, onMenu = { scope.launch { tiroir.open() } }, onNouvelle = chat::nouvelleConversation)
        }
    }
}

@Composable
private fun Intro(vm: OnboardingViewModel, onTerminer: (Boolean) -> Unit, home: HomeViewModel = hiltViewModel()) {
    val lecture by home.derniere.collectAsState(initial = null)
    val etat by vm.etat.collectAsState()
    val (capteurAutorise, autoriserCapteur) = rememberPermissionCapteur(etat == EtatConsentement.DONNE)
    PremierLancement(
        lecture = lecture,
        capteurAutorise = capteurAutorise,
        onAutoriserCapteur = autoriserCapteur,
        onConsentement = vm::accepter,
        onPrenom = vm::enregistrerPrenom,
        onTerminer = onTerminer,
    )
}

/** Attend la lecture des derniers paramètres avant d'afficher le formulaire, pour le pré-remplir. */
@Composable
private fun EcranParametresPdm(onFermer: () -> Unit, vm: ParametresPdmViewModel = hiltViewModel()) {
    BackHandler(onBack = onFermer) // pendant le chargement ; ensuite l'écran gère le retour
    val charges by vm.charges.collectAsState(initial = null)
    val initial = charges ?: return
    ParametresPdmScreen(
        initial = initial.parametres,
        onValider = { vm.enregistrer(it, onFermer) },
        onAnnuler = onFermer,
    )
}
