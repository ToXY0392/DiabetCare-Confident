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
) {
    private var enAttente: EnAttente? = null

    /** Portion proposée dans la dernière question, pour un bouton « oui » à l'écran. */
    val portionProposee: Portion? get() = enAttente?.portion

    /** Libellé de ce bouton, quantité dans la bonne unité : « Oui · 150 g », « Oui · 50 cl ». */
    val reponseRapide: String? get() = enAttente?.let { a -> a.portion?.let { redaction.reponseRapide(a.aliment, it) } }

    /** Chiffres du dernier bilan (null si la dernière réponse n'en était pas un), pour la carte à l'écran. */
    var dernierBilan: Bilan? = null
        private set

    data class Bilan(val glucidesG: Int, val insulineU: Double?)

    private data class EnAttente(val aliment: Aliment, val portion: Portion?)

    fun repondre(message: String, contexte: Contexte): String {
        dernierBilan = null
        enAttente?.let { attente -> return poidsRecu(attente, message, contexte) }

        if (GRIGNOTAGE.matches(message.trim())) return redaction.grignotage()
        if (REPAS.matches(message.trim())) return redaction.repas()
        if (COMME_D_HAB.containsMatchIn(message)) return commeDHab(contexte)

        val trouve = aliments.rechercher(message, max = 1).firstOrNull()
        val evenements = DetecteurContexte.detecter(message)
        if (evenements.isNotEmpty() && (trouve == null || !Boissons.estAlcool(trouve))) {
            return redaction.evenements(evenements)
        }
        val aliment = trouve ?: return redaction.inconnu()
        val grammes = Quantites.grammes(message)
        if (grammes != null) return bilan(aliment, grammes, contexte)
        // Boisson de la liste : personne ne connaît les quantités, on prend la dose de la recette sans demander.
        if (aliment.portionMl != null) return bilan(aliment, Portions.suggerer(aliment, message)!!.grammes, contexte)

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
        val notes = if (Boissons.estAlcool(aliment)) " " + redaction.alcool(Boissons.estSucree(aliment)) else ""
        dernierBilan = Bilan(glucides, null)
        val p = contexte.parametres ?: return redaction.glucidesSeuls(aliment, grammes, glucides) + notes
        // Insuline active inconnue : seule la part repas est proposée, le PDM gère la correction.
        val r = CalculateurDose.estimer(
            p,
            DemandeDose(glucides.toDouble(), contexte.glycemieMgDl, contexte.minuteDuJour, bolusRecent = true),
        )
        return when (r) {
            is ResultatDose.Hypo -> redaction.hypo(r.glycemieMgDl)
            is ResultatDose.Estimation -> {
                // Sous le seuil « peu de glucides », le texte n'avance pas de dose : la carte non plus.
                if (glucides >= Redaction.PEU_DE_GLUCIDES) dernierBilan = Bilan(glucides, r.totalU)
                redaction.repas(aliment, grammes, glucides, r, p.bolusMaxU) + notes
            }
        }
    }

    private fun accepte(message: String): Boolean =
        Regex("""\b(oui|ouais|ok|exact|voila|c.est ca|petit|grand|normal|pareil|meme)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(message.replace("à", "a").replace("ç", "c").replace("ê", "e"))

    private companion object {
        /** Entrées de l'accueil, envoyées telles quelles. */
        val GRIGNOTAGE = Regex("""grignotage|je grignote""", RegexOption.IGNORE_CASE)
        val REPAS = Regex("""repas|je passe à table""", RegexOption.IGNORE_CASE)
        val COMME_D_HAB = Regex("""comme d.hab|comme d.habitude|l.habituel""", RegexOption.IGNORE_CASE)
    }
}
