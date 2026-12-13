package fr.diabetcare.confident.pdm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.diabetcare.confident.core.data.ParametresPdmRepository
import fr.diabetcare.confident.core.model.ParametresPdm
import javax.inject.Inject
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class Charges(val parametres: ParametresPdm?)

@HiltViewModel
class ParametresPdmViewModel @Inject constructor(
    private val repository: ParametresPdmRepository,
) : ViewModel() {
    /** Émis une fois la base lue ; [Charges.parametres] est null si rien n'a encore été validé. */
    val charges = repository.derniers.map { Charges(it) }

    fun enregistrer(parametres: ParametresPdm, ensuite: () -> Unit) {
        viewModelScope.launch {
            repository.enregistrer(parametres)
            ensuite()
        }
    }
}
