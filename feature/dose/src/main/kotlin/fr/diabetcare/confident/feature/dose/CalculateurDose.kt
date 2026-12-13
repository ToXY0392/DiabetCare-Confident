package fr.diabetcare.confident.feature.dose

import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.erreurs
import kotlin.math.floor

/**
 * Estimation déterministe d'un bolus : `glucides / ratio I/G + (glycémie − cible) / facteur de correction`,
 * le second terme étant négatif sous la cible (correction inverse).
 * Jamais de LLM ici. Le PDM reste l'unique décisionnaire : ce calcul n'est qu'une indication.
 */
object CalculateurDose {
    /** Sous ce seuil, aucune dose n'est proposée. */
    const val SEUIL_HYPO_MG_DL = 70

    /** Pas de dose de l'Omnipod 5. */
    const val PAS_U = 0.05

    const val AVERTISSEMENT = "Le PDM reste l'unique décisionnaire."

    fun estimer(parametres: ParametresPdm, demande: DemandeDose): ResultatDose {
        require(parametres.erreurs().isEmpty()) { "Paramètres PDM invalides" }
        require(demande.glucidesG >= 0.0) { "Glucides négatifs" }
        require(demande.minuteDuJour in 0 until 24 * 60) { "Heure invalide" }

        val glycemie = demande.glycemieMgDl
        if (glycemie != null && glycemie < SEUIL_HYPO_MG_DL) return ResultatDose.Hypo(glycemie)

        val minute = demande.minuteDuJour
        val doseRepas = demande.glucidesG / parametres.ratioIG.enVigueur(minute)

        val cible = parametres.glycemieCible.enVigueur(minute)
        val (correction, sansCorrection) = when {
            glycemie == null -> 0.0 to SansCorrection.GLYCEMIE_INCONNUE
            // Correction inverse, comme le PDM : sous la cible, la dose repas est réduite, même après un bolus récent.
            glycemie < cible -> (glycemie - cible) / parametres.facteurCorrection.enVigueur(minute) to null
            demande.bolusRecent -> 0.0 to SansCorrection.BOLUS_RECENT
            glycemie <= parametres.corrigerAuDessusDe.enVigueur(minute) -> 0.0 to SansCorrection.SOUS_LE_SEUIL
            else -> (glycemie - cible) / parametres.facteurCorrection.enVigueur(minute) to null
        }

        val brut = arrondirAuPas((doseRepas + correction).coerceAtLeast(0.0))
        val plafonne = brut > parametres.bolusMaxU
        return ResultatDose.Estimation(
            doseRepasU = arrondirAuPas(doseRepas),
            correctionU = arrondirAuPas(correction),
            totalU = if (plafonne) arrondirAuPas(parametres.bolusMaxU) else brut,
            plafonneAuBolusMax = plafonne,
            sansCorrection = sansCorrection,
        )
    }

    /** Paramètres validés : le premier segment commence à 00:00, il y a toujours une valeur en vigueur. */
    private fun List<Segment>.enVigueur(minute: Int): Double = last { it.debutMinutes <= minute }.valeur

    /** Arrondi vers le bas au pas de 0,05 U : jamais plus que le calcul. */
    internal fun arrondirAuPas(u: Double): Double = floor(u / PAS_U + 1e-9) * PAS_U
}

data class DemandeDose(
    val glucidesG: Double,
    /** null : glycémie inconnue (pas de lecture récente ni de saisie). */
    val glycemieMgDl: Int?,
    /** Minutes depuis minuit, pour choisir les segments en vigueur. */
    val minuteDuJour: Int,
    /** Bolus fait pendant la durée d'action de l'insuline : l'insuline active est inconnue. */
    val bolusRecent: Boolean,
)

enum class SansCorrection(val message: String) {
    GLYCEMIE_INCONNUE("Glycémie inconnue : aucune correction calculée."),
    BOLUS_RECENT("Bolus récent : de l'insuline est encore active, aucune correction calculée."),
    SOUS_LE_SEUIL("Glycémie sous le seuil de correction."),
}

sealed interface ResultatDose {
    data class Hypo(val glycemieMgDl: Int) : ResultatDose

    data class Estimation(
        val doseRepasU: Double,
        val correctionU: Double,
        val totalU: Double,
        val plafonneAuBolusMax: Boolean,
        val sansCorrection: SansCorrection?,
    ) : ResultatDose
}
