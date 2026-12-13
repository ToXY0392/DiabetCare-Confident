package fr.diabetcare.confident.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.diabetcare.confident.core.data.ConsentementRepository
import fr.diabetcare.confident.core.data.ProfilRepository
import fr.diabetcare.confident.core.model.Consentement
import fr.diabetcare.confident.core.model.VERSION_AVERTISSEMENTS_COURANTE
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class EtatConsentement { CHARGEMENT, REQUIS, DONNE }

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: ConsentementRepository,
    private val profil: ProfilRepository,
) : ViewModel() {

    val prenom: StateFlow<String?> = profil.prenom
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun enregistrerPrenom(prenom: String) {
        viewModelScope.launch { profil.enregistrerPrenom(prenom.replaceFirstChar { it.uppercase() }) }
    }

    val etat: StateFlow<EtatConsentement> = repository.dernier
        .map { c ->
            if (c != null && c.versionAvertissements >= VERSION_AVERTISSEMENTS_COURANTE) {
                EtatConsentement.DONNE
            } else {
                EtatConsentement.REQUIS
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EtatConsentement.CHARGEMENT)

    fun accepter() {
        viewModelScope.launch {
            repository.enregistrer(Consentement(VERSION_AVERTISSEMENTS_COURANTE, System.currentTimeMillis()))
        }
    }
}
