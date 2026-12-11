package fr.diabetcare.confident.feature.assistant

import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.context.Evenement
import fr.diabetcare.confident.feature.meal.Aliment
import fr.diabetcare.confident.feature.meal.Portion
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Mise en mots : amicale, rassurante, courte (2 ou 3 phrases), tutoiement, jamais alarmiste.
 * Observation → conseil → réassurance. Plusieurs variantes pour ne pas radoter.
 */
class Redaction(private val hasard: Random = Random.Default) {
    /** À partir de ce bolus, on rassure sur la taille du chiffre. */
    private val gros = 5.0

    private companion object {
        /** En dessous, pas de chiffre d'insuline : ce serait anecdotique. */
        const val PEU_DE_GLUCIDES = 5
    }

    fun inconnu() = choisir(
        "Je ne retrouve pas cet aliment 🤔 Tu peux me le dire autrement ? Par exemple « chips », « coca » ou « pizza ».",
        "Hmm, celui-là je ne le connais pas. Essaie avec un autre mot, genre « croissant » ou « bière » ?",
    )

    fun demanderPoids(aliment: Aliment, portion: Portion?): String {
        val quoi = court(aliment)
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
        "Ok, ${court(aliment)} ! La dernière fois c'était ${g(grammes)}, pareil ? Sinon dis-moi le poids.",
        "Ça marche. Comme la dernière fois, ${g(grammes)} ? Ou donne-moi un autre poids.",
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

    fun apresSport() = "Avec ton sport, ta glycémie peut baisser plus facilement."

    fun pasEncoreDHabitude() =
        "Je ne connais pas encore tes habitudes 🙂 Dis-moi ce que tu as mangé, je m'en souviendrai."

    fun poidsIncompris(portion: Portion?): String =
        if (portion != null) "Je n'ai pas saisi le poids 😅 Dis-moi un chiffre en grammes, ou « oui » pour ${portion.libelle} (${g(portion.grammes)})."
        else "Je n'ai pas saisi le poids 😅 Dis-moi juste un chiffre en grammes, par exemple 100."

    fun glucidesSeuls(aliment: Aliment, grammes: Double, glucides: Int) =
        "${g(grammes)} de ${court(aliment)}, ça fait environ $glucides g de glucides. " +
            "Renseigne tes réglages PDM et je pourrai te donner une idée d'insuline. 👍"

    fun hypo(glycemieMgDl: Int) =
        "Tu es à $glycemieMgDl mg/dL, donc un peu bas : pas de bolus pour l'instant, resucre-toi d'abord selon ton protocole. " +
            "Ça va remonter, je garde un œil sur ton capteur. 💙"

    fun repas(aliment: Aliment, grammes: Double, glucides: Int, r: ResultatDose.Estimation, bolusMaxU: Double): String {
        val observation = "${g(grammes)} de ${court(aliment)}, ça fait environ $glucides g de glucides."
        if (r.totalU == 0.0 || glucides < PEU_DE_GLUCIDES) return "$observation C'est très peu, pas de quoi t'inquiéter. 👍"

        val conseil = if (r.plafonneAuBolusMax) {
            "Avec tes réglages, ça dépasse ton bolus maximum (${u(bolusMaxU)}) : regarde ce que ton PDM te propose."
        } else {
            choisir(
                "Avec tes réglages, compte autour de ${u(r.totalU)} pour ce repas, à confirmer sur ton PDM.",
                "Avec tes réglages, ça ferait environ ${u(r.totalU)} pour ce repas. Ton PDM a le dernier mot.",
            )
        }
        val reassurance = if (r.totalU >= gros || r.plafonneAuBolusMax) {
            choisir(
                "Ça peut paraître beaucoup, mais c'est normal pour cette quantité de glucides. 💪",
                "Le chiffre peut impressionner, c'est juste proportionnel à ce que tu as mangé. Tout va bien. 💪",
            )
        } else {
            choisir("Rien d'inquiétant. 👍", "Tranquille, c'est sous contrôle. 👍", "Tout roule. 👍")
        }
        return "$observation $conseil $reassurance"
    }

    private fun choisir(vararg variantes: String) = variantes[hasard.nextInt(variantes.size)]

    /** « Chips de pommes de terre nature ou aromatisées » → « chips de pommes de terre ». */
    private fun court(a: Aliment) = a.nom.substringBefore(",").substringBefore(" nature").substringBefore(" (").lowercase()

    private fun majuscule(s: String) = s.replaceFirstChar { it.uppercase() }

    private fun g(grammes: Double) = "${grammes.roundToInt()} g"

    private fun u(unites: Double): String {
        val arrondi = (unites * 100).roundToInt() / 100.0
        val texte = if (arrondi % 1.0 == 0.0) arrondi.toInt().toString() else arrondi.toString().replace('.', ',')
        return "$texte U"
    }
}
