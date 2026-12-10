package fr.diabetcare.confident

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import fr.diabetcare.confident.onboarding.EtatConsentement
import fr.diabetcare.confident.onboarding.OnboardingScreen
import fr.diabetcare.confident.onboarding.OnboardingViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    val vm: OnboardingViewModel = hiltViewModel()
                    val etat by vm.etat.collectAsState()
                    when (etat) {
                        EtatConsentement.CHARGEMENT -> Unit
                        EtatConsentement.REQUIS -> OnboardingScreen(onAccepter = vm::accepter)
                        EtatConsentement.DONNE -> Box(contentAlignment = Alignment.Center) {
                            Text("Salut 👋 DiabetCare Confident arrive bientôt.")
                        }
                    }
                }
            }
        }
    }
}
