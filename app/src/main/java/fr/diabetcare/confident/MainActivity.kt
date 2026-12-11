package fr.diabetcare.confident

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import fr.diabetcare.confident.dose.EstimationDoseScreen
import fr.diabetcare.confident.feature.pdmscan.ParametresPdmScreen
import fr.diabetcare.confident.home.HomeScreen
import fr.diabetcare.confident.onboarding.EtatConsentement
import fr.diabetcare.confident.onboarding.OnboardingScreen
import fr.diabetcare.confident.onboarding.OnboardingViewModel
import fr.diabetcare.confident.pdm.ParametresPdmViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                // safeDrawingPadding : rien sous la barre d'état, la barre de navigation ni le clavier.
                Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding()) {
                    val vm: OnboardingViewModel = hiltViewModel()
                    val etat by vm.etat.collectAsState()
                    var ecran by rememberSaveable { mutableStateOf(Ecran.ACCUEIL) }
                    val accueil = { ecran = Ecran.ACCUEIL }
                    when (etat) {
                        EtatConsentement.CHARGEMENT -> Unit
                        EtatConsentement.REQUIS -> OnboardingScreen(onAccepter = vm::accepter)
                        EtatConsentement.DONNE -> when (ecran) {
                            Ecran.ACCUEIL -> HomeScreen(
                                hiltViewModel(),
                                onParametresPdm = { ecran = Ecran.PARAMETRES_PDM },
                                onEstimerDose = { ecran = Ecran.ESTIMATION_DOSE },
                            )
                            Ecran.PARAMETRES_PDM -> EcranParametresPdm(onFermer = accueil)
                            Ecran.ESTIMATION_DOSE -> {
                                BackHandler(onBack = accueil)
                                EstimationDoseScreen(
                                    hiltViewModel(),
                                    onParametresPdm = { ecran = Ecran.PARAMETRES_PDM },
                                    onFermer = accueil,
                                )
                            }
                        }
                    }
                } }
            }
        }
    }
}

private enum class Ecran { ACCUEIL, PARAMETRES_PDM, ESTIMATION_DOSE }

/** Attend la lecture des derniers paramètres avant d'afficher le formulaire, pour le pré-remplir. */
@Composable
private fun EcranParametresPdm(onFermer: () -> Unit, vm: ParametresPdmViewModel = hiltViewModel()) {
    BackHandler(onBack = onFermer)
    val charges by vm.charges.collectAsState(initial = null)
    val initial = charges ?: return
    ParametresPdmScreen(
        initial = initial.parametres,
        onValider = { vm.enregistrer(it, onFermer) },
        onAnnuler = onFermer,
    )
}
