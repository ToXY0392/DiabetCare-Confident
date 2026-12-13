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

    /** Un aliment de la phrase, avec sa quantité (null : à demander). */
    private data class Item(val aliment: Aliment, val grammes: Double?, val nombre: Int? = null)

    /** Question en cours sur [aliment] ; [items] : toute la phrase, dans l'ordre (plusieurs aliments). */
    private data class EnAttente(val aliment: Aliment, val portion: Portion?, val items: List<Item> = emptyList())

    /** Une question de quantité est en cours : la réponse ne doit pas être découpée en aliments. */
    val attendUneQuantite: Boolean get() = enAttente != null

    /**
     * [elements] : la phrase découpée par le modèle local en (aliment, nombre dit), ou null. Utilisés seulement
     * s'ils sont plusieurs et tous trouvés dans la base ; sinon l'analyseur habituel répond.
     */
    fun repondre(message: String, contexte: Contexte, elements: List<Pair<String, Double?>>? = null): String {
        dernierBilan = null
        enAttente?.let { attente -> return poidsRecu(attente, message, contexte) }

        if (GRIGNOTAGE.matches(message.trim())) return redaction.grignotage()
        if (REPAS.matches(message.trim())) return redaction.repas()
        if (COMME_D_HAB.containsMatchIn(message)) return commeDHab(contexte)
        resoudre(elements, message)?.let { items -> return suite(items, contexte) }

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
        return redaction.demanderPoids(aliment, portion, compte(elements?.singleOrNull()?.second))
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
        if (attente.items.isEmpty()) return bilan(attente.aliment, grammes, contexte)
        val i = attente.items.indexOfFirst { it.grammes == null }
        return suite(attente.items.toMutableList().also { it[i] = it[i].copy(grammes = grammes) }, contexte)
    }

    /** Plusieurs aliments : demande la quantité du premier qui n'en a pas, sinon bilan de l'ensemble. */
    private fun suite(items: List<Item>, contexte: Contexte): String {
        val manque = items.firstOrNull { it.grammes == null }
            ?: return bilan(items.map { it.aliment to it.grammes!! }, contexte)
        val portion = Portions.suggerer(manque.aliment, manque.aliment.nom)
        enAttente = EnAttente(manque.aliment, portion, items)
        return redaction.demanderPoids(manque.aliment, portion, manque.nombre)
    }

    /**
     * Éléments découpés par le modèle → aliments de la base, ou null (l'analyseur habituel prend le relais).
     * Deux éléments qui forment une boisson connue sont recollés : « whisky » + « coca » → Whisky Coca.
     */
    private fun resoudre(elements: List<Pair<String, Double?>>?, message: String): List<Item>? {
        if (elements == null || elements.size < 2) return null
        val recolles = mutableListOf<Pair<String, Double?>>()
        var i = 0
        while (i < elements.size) {
            val suivant = elements.getOrNull(i + 1)
            val ensemble = suivant?.let { "${elements[i].first} ${it.first}" }
            if (ensemble != null && boissonExacte(ensemble) != null) {
                recolles += ensemble to (elements[i].second ?: suivant.second)
                i += 2
            } else {
                recolles += elements[i]
                i++
            }
        }
        if (recolles.size < 2) return null
        return recolles.map { (nom, nombre) ->
            val aliment = boissonExacte(nom) ?: aliments.rechercher(nom, max = 1).firstOrNull() ?: return null
            Item(aliment, quantite(aliment, nombre, message), compte(nombre))
        }
    }

    /** Nombre dit qui compte des choses (2 parts), et non un poids ; null sinon. */
    private fun compte(nombre: Double?): Int? =
        nombre?.takeIf { it >= 2 && it < UNITES_MAX && it % 1.0 == 0.0 }?.toInt()

    /** Boisson de la liste dont le nom ou un surnom est exactement [nom]. */
    private fun boissonExacte(nom: String): Aliment? {
        val n = normaliser(nom)
        return aliments.rechercher(nom, max = 1).firstOrNull()
            ?.takeIf { a -> a.portionMl != null && (normaliser(a.nom) == n || a.variantes.any { normaliser(it) == n }) }
    }

    /**
     * Nombre dit → grammes (ml pour une boisson). Petit nombre : des unités (2 parts, 3 bières) ; grand nombre :
     * un poids ou un volume (200 g, 50 cl), « cl » relu dans la phrase. Sans nombre : la portion habituelle.
     */
    private fun quantite(aliment: Aliment, nombre: Double?, message: String): Double? {
        val unite = aliment.portionMl ?: Portions.suggerer(aliment, aliment.nom)?.grammes
        if (nombre == null) return unite
        if (nombre < UNITES_MAX) return unite?.let { it * nombre }
        val n = if (nombre % 1.0 == 0.0) nombre.toInt().toString() else nombre.toString()
        return if (Regex("""\b${Regex.escape(n)}\s*cl\b""", RegexOption.IGNORE_CASE).containsMatchIn(message)) nombre * 10 else nombre
    }

    private fun bilan(aliment: Aliment, grammes: Double, contexte: Contexte): String = bilan(listOf(aliment to grammes), contexte)

    private fun bilan(items: List<Pair<Aliment, Double>>, contexte: Contexte): String {
        val glucides = items.sumOf { (a, g) -> a.glucides(g) }.roundToInt()
        items.forEach { (a, g) -> noterRepas(a, g, a.glucides(g).roundToInt()) }
        val alcools = items.map { it.first }.filter(Boissons::estAlcool)
        val notes = if (alcools.isNotEmpty()) " " + redaction.alcool(alcools.any(Boissons::estSucree)) else ""
        dernierBilan = Bilan(glucides, null)
        val p = contexte.parametres ?: return redaction.glucidesSeuls(items, glucides) + notes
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
                redaction.repas(items, glucides, r, p.bolusMaxU) + notes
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

        /** En dessous, un nombre dit compte des unités (parts, verres) ; au-dessus, des grammes ou des ml. */
        const val UNITES_MAX = 20.0

        fun normaliser(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
    }
}
