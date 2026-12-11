package fr.diabetcare.confident.feature.assistant

import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.feature.dose.CalculateurDose
import fr.diabetcare.confident.feature.dose.DemandeDose
import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.meal.Aliment
import fr.diabetcare.confident.feature.meal.BaseAliments
import fr.diabetcare.confident.feature.meal.Portion
import fr.diabetcare.confident.feature.meal.Portions
import fr.diabetcare.confident.feature.meal.Quantites
import kotlin.math.roundToInt

/** Ce que l'assistant sait au moment de répondre. */
data class Contexte(
    /** null : réglages PDM pas encore renseignés. */
    val parametres: ParametresPdm?,
    /** Dernière lecture G7 récente, null sinon. */
    val glycemieMgDl: Int?,
    val minuteDuJour: Int,
)

/**
 * Conversation « j'ai mangé ça » : aliment → poids → glucides → idée d'insuline pour ce repas.
 * Les chiffres viennent de la table Ciqual et du calcul déterministe ; [Redaction] ne fait que les mettre en mots.
 * Le PDM reste l'unique décisionnaire.
 */
class Assistant(private val aliments: BaseAliments, private val redaction: Redaction = Redaction()) {
    private var enAttente: EnAttente? = null

    private data class EnAttente(val aliment: Aliment, val portion: Portion?)

    fun repondre(message: String, contexte: Contexte): String {
        enAttente?.let { attente -> return poidsRecu(attente, message, contexte) }

        val aliment = aliments.rechercher(message, max = 1).firstOrNull() ?: return redaction.inconnu()
        val grammes = Quantites.grammes(message)
        if (grammes != null) return bilan(aliment, grammes, contexte)

        val portion = Portions.suggerer(aliment, message)
        enAttente = EnAttente(aliment, portion)
        return redaction.demanderPoids(aliment, portion)
    }

    private fun poidsRecu(attente: EnAttente, message: String, contexte: Contexte): String {
        val grammes = Quantites.grammes(message)
            ?: attente.portion?.takeIf { accepte(message) }?.grammes
            ?: return redaction.poidsIncompris(attente.portion)
        enAttente = null
        return bilan(attente.aliment, grammes, contexte)
    }

    private fun bilan(aliment: Aliment, grammes: Double, contexte: Contexte): String {
        val glucides = aliment.glucides(grammes).roundToInt()
        val p = contexte.parametres ?: return redaction.glucidesSeuls(aliment, grammes, glucides)
        // Insuline active inconnue : seule la part repas est proposée, le PDM gère la correction.
        val r = CalculateurDose.estimer(
            p,
            DemandeDose(glucides.toDouble(), contexte.glycemieMgDl, contexte.minuteDuJour, bolusRecent = true),
        )
        return when (r) {
            is ResultatDose.Hypo -> redaction.hypo(r.glycemieMgDl)
            is ResultatDose.Estimation -> redaction.repas(aliment, grammes, glucides, r, p.bolusMaxU)
        }
    }

    private fun accepte(message: String): Boolean =
        Regex("""\b(oui|ouais|ok|exact|voila|c.est ca|petit|grand|normal)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(message.replace("à", "a").replace("ç", "c"))
}
