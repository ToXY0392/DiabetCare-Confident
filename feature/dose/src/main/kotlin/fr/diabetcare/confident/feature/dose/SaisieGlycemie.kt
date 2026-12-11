package fr.diabetcare.confident.feature.dose

import fr.diabetcare.confident.core.model.MG_DL_PAR_MMOL_L
import kotlin.math.roundToInt

/** Contrôle d'une glycémie tapée à la main, avant tout calcul. */
object SaisieGlycemie {
    /** Plage plausible d'une glycémie, en mg/dL. */
    val PLAGE_MG_DL = 20..600

    sealed interface Resultat {
        data class Ok(val mgDl: Int) : Resultat
        data class Refus(val message: String) : Resultat
    }

    /** [valeur] dans l'unité affichée ([mmol] = mmol/L, sinon mg/dL). */
    fun verifier(valeur: Double, mmol: Boolean): Resultat {
        val mgDl = (if (mmol) valeur * MG_DL_PAR_MMOL_L else valeur).roundToInt()
        if (mgDl in PLAGE_MG_DL) return Resultat.Ok(mgDl)
        // Confusion fréquente en France : 1,8 g/L tapé dans un champ en mg/dL.
        if (!mmol && valeur > 0 && valeur < 6) {
            val enMgDl = (valeur * 100).roundToInt()
            return Resultat.Refus("Valeur improbable. Saisie en g/L ? ${formater(valeur)} g/L = $enMgDl mg/dL : tapez $enMgDl.")
        }
        return Resultat.Refus("Valeur improbable : vérifiez la glycémie et son unité.")
    }

    private fun formater(v: Double) = v.toString().removeSuffix(".0").replace('.', ',')
}
