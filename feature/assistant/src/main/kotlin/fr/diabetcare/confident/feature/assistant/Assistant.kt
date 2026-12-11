package fr.diabetcare.confident.feature.assistant

import fr.diabetcare.confident.core.model.Habitudes
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.feature.dose.CalculateurDose
import fr.diabetcare.confident.feature.dose.DemandeDose
import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.context.DetecteurContexte
import fr.diabetcare.confident.feature.context.Evenement
import fr.diabetcare.confident.feature.meal.Aliment
import fr.diabetcare.confident.feature.meal.Boissons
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
    /** Appris de l'historique des repas. */
    val habitudes: Habitudes = Habitudes(),
    /** Sport annoncé il y a peu : la glycémie peut baisser plus facilement. */
    val sportRecent: Boolean = false,
)

/**
 * Conversation « j'ai mangé ça » : aliment → poids → glucides → idée d'insuline pour ce repas.
 * Les chiffres viennent de la table Ciqual et du calcul déterministe ; [Redaction] ne fait que les mettre en mots.
 * Le PDM reste l'unique décisionnaire.
 */
class Assistant(
    private val aliments: BaseAliments,
    private val redaction: Redaction = Redaction(),
    /** Appelé à chaque repas chiffré, pour l'historique : (aliment, grammes, glucides). */
    private val noterRepas: (Aliment, Double, Int) -> Unit = { _, _, _ -> },
    /** Appelé quand l'utilisateur annonce du sport, pour s'en souvenir quelques heures. */
    private val noterSport: () -> Unit = {},
) {
    private var enAttente: EnAttente? = null

    private data class EnAttente(val aliment: Aliment, val portion: Portion?)

    fun repondre(message: String, contexte: Contexte): String {
        enAttente?.let { attente -> return poidsRecu(attente, message, contexte) }

        if (COMME_D_HAB.containsMatchIn(message)) return commeDHab(contexte)

        val trouve = aliments.rechercher(message, max = 1).firstOrNull()
        val evenements = DetecteurContexte.detecter(message)
        if (evenements.isNotEmpty() && (trouve == null || !Boissons.estAlcool(trouve))) {
            if (Evenement.SPORT in evenements) noterSport()
            return redaction.evenements(evenements)
        }
        val aliment = trouve ?: return redaction.inconnu()
        val grammes = Quantites.grammes(message)
        if (grammes != null) return bilan(aliment, grammes, contexte)

        val dernier = contexte.habitudes.derniersPoids[aliment.code]
        if (dernier != null) {
            enAttente = EnAttente(aliment, Portion("comme la dernière fois", dernier))
            return redaction.demanderPoidsCommeAvant(aliment, dernier)
        }
        val portion = Portions.suggerer(aliment, message)
        enAttente = EnAttente(aliment, portion)
        return redaction.demanderPoids(aliment, portion)
    }

    private fun commeDHab(contexte: Contexte): String {
        val code = contexte.habitudes.habituel ?: return redaction.pasEncoreDHabitude()
        val aliment = aliments.trouver(code) ?: return redaction.pasEncoreDHabitude()
        val grammes = contexte.habitudes.derniersPoids[code] ?: return redaction.pasEncoreDHabitude()
        return bilan(aliment, grammes, contexte)
    }

    private fun poidsRecu(attente: EnAttente, message: String, contexte: Contexte): String {
        val grammes = Quantites.grammes(message)
            ?: attente.portion?.takeIf { accepte(message) }?.grammes
            ?: return redaction.poidsIncompris(attente.aliment, attente.portion)
        enAttente = null
        return bilan(attente.aliment, grammes, contexte)
    }

    private fun bilan(aliment: Aliment, grammes: Double, contexte: Contexte): String {
        val glucides = aliment.glucides(grammes).roundToInt()
        noterRepas(aliment, grammes, glucides)
        val notes = listOfNotNull(
            redaction.alcool(Boissons.estSucree(aliment)).takeIf { Boissons.estAlcool(aliment) },
            redaction.apresSport().takeIf { contexte.sportRecent },
        ).joinToString("") { " $it" }
        val p = contexte.parametres ?: return redaction.glucidesSeuls(aliment, grammes, glucides) + notes
        // Insuline active inconnue : seule la part repas est proposée, le PDM gère la correction.
        val r = CalculateurDose.estimer(
            p,
            DemandeDose(glucides.toDouble(), contexte.glycemieMgDl, contexte.minuteDuJour, bolusRecent = true),
        )
        return when (r) {
            is ResultatDose.Hypo -> redaction.hypo(r.glycemieMgDl)
            is ResultatDose.Estimation -> redaction.repas(aliment, grammes, glucides, r, p.bolusMaxU) + notes
        }
    }

    private fun accepte(message: String): Boolean =
        Regex("""\b(oui|ouais|ok|exact|voila|c.est ca|petit|grand|normal|pareil|meme)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(message.replace("à", "a").replace("ç", "c").replace("ê", "e"))

    private companion object {
        val COMME_D_HAB = Regex("""comme d.hab|comme d.habitude|l.habituel""", RegexOption.IGNORE_CASE)
    }
}
