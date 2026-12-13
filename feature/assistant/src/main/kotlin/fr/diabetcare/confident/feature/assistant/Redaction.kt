package fr.diabetcare.confident.feature.assistant

import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.context.Evenement
import fr.diabetcare.confident.feature.meal.Aliment
import fr.diabetcare.confident.feature.meal.Boissons
import fr.diabetcare.confident.feature.meal.Portion
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Mise en mots : amicale, rassurante, courte (2 ou 3 phrases), tutoiement, jamais alarmiste.
 * Observation → conseil → réassurance. Plusieurs variantes pour ne pas radoter.
 */
class Redaction(private val hasard: Random = Random.Default) {
    internal companion object {
        /** En dessous, pas de chiffre d'insuline : ce serait anecdotique. */
        const val PEU_DE_GLUCIDES = 5
    }

    /** Entrée « Grignotage » de l'accueil : une seule question, formulée de dix façons. */
    fun grignotage() = choisir(
        "Tu grignotes quoi ?", "Qu'est-ce qui te fait envie ?", "Qu'est-ce que tu as trouvé ?",
        "Dis-moi tout, tu prends quoi ?", "Une petite pause ? Tu manges quoi ?", "Raconte, tu as pris quoi ?",
        "C'est quoi, cette fois ?", "Sucré ou salé ?", "Tu as craqué pour quoi ?", "Allez, tu goûtes quoi ?",
    )

    /** Entrée « Repas » de l'accueil. */
    fun repas() = "Qu'est-ce qu'il y a au menu ? Décris-moi ton assiette, même en gros."

    fun inconnu() = choisir(
        "Je ne retrouve pas cet aliment 🤔 Tu peux me le dire autrement ? Par exemple « chips », « coca » ou « pizza ».",
        "Hmm, celui-là je ne le connais pas. Essaie avec un autre mot, genre « croissant » ou « bière » ?",
    )

    fun demanderPoids(aliment: Aliment, portion: Portion?, nombre: Int? = null): String {
        val quoi = court(aliment)
        // Sans portion connue, la quantité dite est rappelée : on demande le poids de l'ensemble.
        if (portion == null && nombre != null && !Boissons.estBoisson(aliment)) return choisir(
            "Ok, $quoi ! Tes $nombre, ça fait combien de grammes en tout ?",
            "Ça marche, $nombre ! Ça pèse combien en tout, en grammes ?",
        )
        if (Boissons.estBoisson(aliment)) {
            return if (portion != null) choisir(
                "Ok, $quoi ! Tu en as bu combien ? ${majuscule(portion.libelle)}, c'est souvent ${q(aliment, portion.grammes)}.",
                "Ça marche. Quelle quantité, en cl ? Pour info, ${portion.libelle} fait environ ${q(aliment, portion.grammes)}.",
            ) else "Ok, $quoi ! Tu en as bu combien, à peu près ? Donne-moi une quantité en cl."
        }
        return if (portion != null) {
            choisir(
                "Ok, $quoi ! Ça pesait combien ? ${majuscule(portion.libelle)}, c'est souvent ${g(portion.grammes)}.",
                "Ça marche. Tu en as pris combien, en grammes ? Pour info, ${portion.libelle} fait environ ${g(portion.grammes)}.",
            )
        } else {
            choisir(
                "Ok, $quoi ! Ça pesait combien, à peu près ? Donne-moi un poids en grammes.",
                "Ça marche. Tu en as mangé combien, en grammes ?",
            )
        }
    }

    fun demanderPoidsCommeAvant(aliment: Aliment, grammes: Double) = choisir(
        "Ok, ${court(aliment)} ! La dernière fois c'était ${q(aliment, grammes)}, pareil ? Sinon dis-moi la quantité.",
        "Ça marche. Comme la dernière fois, ${q(aliment, grammes)} ? Ou donne-moi une autre quantité.",
    )

    fun evenements(e: Set<Evenement>): String {
        val sport = "Pense à activer le mode Activité de ton PDM. 💪"
        val soiree = "Petit rappel : l'alcool peut faire baisser la glycémie, et les boissons sucrées la faire monter."
        return when {
            Evenement.SPORT in e && Evenement.SOIREE in e -> "Belle journée en vue ! $sport $soiree"
            Evenement.SPORT in e -> choisir("Bon sport ! $sport", "Profite bien ! $sport")
            else -> choisir(
                "Bonne soirée ! 🎉 $soiree Dis-moi ce que tu bois ou manges, je t'aide.",
                "Amuse-toi bien ! 🎉 $soiree Raconte-moi ce que tu prends, je t'aide.",
            )
        }
    }

    fun alcool(sucree: Boolean) =
        if (sucree) "L'alcool peut faire baisser la glycémie, mais ce verre est sucré : il peut aussi la faire monter."
        else "Petit rappel : l'alcool peut faire baisser la glycémie."


    fun reponseRapide(aliment: Aliment, portion: Portion) = "Oui · ${q(aliment, portion.grammes)}"

    fun pasEncoreDHabitude() =
        "Je ne connais pas encore tes habitudes 🙂 Dis-moi ce que tu as mangé, je m'en souviendrai."

    fun poidsIncompris(aliment: Aliment, portion: Portion?): String {
        val unite = if (Boissons.estBoisson(aliment)) "en cl, par exemple 33 cl" else "en grammes, par exemple 100"
        return if (portion != null) "Je n'ai pas saisi la quantité 😅 Dis-moi un chiffre $unite, ou « oui » pour ${portion.libelle} (${q(aliment, portion.grammes)})."
        else "Je n'ai pas saisi la quantité 😅 Dis-moi juste un chiffre $unite."
    }

    fun glucidesSeuls(aliment: Aliment, grammes: Double, glucides: Int) = glucidesSeuls(listOf(aliment to grammes), glucides)

    fun glucidesSeuls(items: List<Pair<Aliment, Double>>, glucides: Int) =
        "${quoi(items)}, ça fait environ $glucides g de glucides. " +
            "Renseigne tes réglages PDM et je pourrai te donner une idée d'insuline. 👍"

    fun hypo(glycemieMgDl: Int) =
        "Tu es à $glycemieMgDl mg/dL, donc un peu bas : pas de bolus pour l'instant, resucre-toi d'abord selon ton protocole. " +
            "Ça va remonter, je garde un œil sur ton capteur. 💙"

    fun repas(aliment: Aliment, grammes: Double, glucides: Int, r: ResultatDose.Estimation, bolusMaxU: Double) =
        repas(listOf(aliment to grammes), glucides, r, bolusMaxU)

    /** Bilan d'un ou plusieurs aliments : glucides au total, une seule idée d'insuline. */
    fun repas(items: List<Pair<Aliment, Double>>, glucides: Int, r: ResultatDose.Estimation, bolusMaxU: Double): String {
        val observation = "${quoi(items)}, ça fait environ $glucides g de glucides."
        if (r.totalU == 0.0 || glucides < PEU_DE_GLUCIDES) return "$observation C'est très peu. 👍"

        val conseil = if (r.plafonneAuBolusMax) {
            "Avec tes réglages, ça dépasse ton bolus maximum (${u(bolusMaxU)}) : regarde ce que ton PDM te propose."
        } else {
            val ce = if (items.size == 1 && Boissons.estBoisson(items[0].first)) "ce verre" else "ce repas"
            choisir(
                "Avec tes réglages, compte autour de ${u(r.totalU)} pour $ce, à confirmer sur ton PDM.",
                "Avec tes réglages, ça ferait environ ${u(r.totalU)} pour $ce. Ton PDM a le dernier mot.",
            )
        }
        return "$observation $conseil"
    }

    private fun choisir(vararg variantes: String) = variantes[hasard.nextInt(variantes.size)]

    /** « Un verre de mojito », « 2 parts… » : « 200 g de pâtes, un verre de coca et 50 g de pain ». */
    private fun quoi(items: List<Pair<Aliment, Double>>): String {
        val morceaux = items.map { (a, g) -> "${q(a, g)} de ${court(a)}" }
        val texte = if (morceaux.size == 1) morceaux[0] else morceaux.dropLast(1).joinToString(", ") + " et " + morceaux.last()
        return majuscule(texte)
    }

    /** « Chips de pommes de terre nature ou aromatisées » → « chips de pommes de terre ». */
    private fun court(a: Aliment) = a.nom.replace(Regex("""\s*".*?""""), "").substringBefore(",").substringBefore(" nature").substringBefore(" (").lowercase()

    private fun majuscule(s: String) = s.replaceFirstChar { it.uppercase() }

    private fun g(grammes: Double) = "${grammes.roundToInt()} g"

    /**
     * Boisson : en cl (1 ml ≈ 1 g, la table Ciqual étant pour 100 g) ; sinon en grammes.
     * Boisson de la liste à la dose de sa recette : « un verre », le volume exact étant inconnu
     * quand la recette dit « compléter » (eau gazeuse du Mojito…).
     */
    private fun q(aliment: Aliment, grammes: Double): String {
        if (aliment.portionMl == grammes) return "un verre"
        if (!Boissons.estBoisson(aliment)) return g(grammes)
        val cl = (grammes / 10 * 10).roundToInt() / 10.0
        return (if (cl % 1.0 == 0.0) cl.toInt().toString() else cl.toString().replace('.', ',')) + " cl"
    }

    private fun u(unites: Double): String {
        val arrondi = (unites * 100).roundToInt() / 100.0
        val texte = if (arrondi % 1.0 == 0.0) arrondi.toInt().toString() else arrondi.toString().replace('.', ',')
        return "$texte U"
    }
}
