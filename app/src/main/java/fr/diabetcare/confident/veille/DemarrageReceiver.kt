package fr.diabetcare.confident.veille

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import fr.diabetcare.confident.core.data.ConsentementRepository
import fr.diabetcare.confident.core.data.RepasRepository
import fr.diabetcare.confident.core.model.VERSION_AVERTISSEMENTS_COURANTE
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Après un redémarrage du téléphone : reprend la veille si l'utilisateur avait déjà donné son accord. */
@AndroidEntryPoint
class DemarrageReceiver : BroadcastReceiver() {
    @Inject lateinit var consentements: ConsentementRepository
    @Inject lateinit var repas: RepasRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val enCours = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val c = consentements.dernier.first()
                if (c != null && c.versionAvertissements >= VERSION_AVERTISSEMENTS_COURANTE) {
                    VeilleCapteurService.demarrer(context)
                    // Les alarmes ne survivent pas au redémarrage.
                    RappelRepas.planifier(context, repas)
                }
            } finally {
                enCours.finish()
            }
        }
    }
}
