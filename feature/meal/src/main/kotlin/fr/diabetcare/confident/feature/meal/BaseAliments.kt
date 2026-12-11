package fr.diabetcare.confident.feature.meal

import java.io.Reader
import java.text.Normalizer

/** Aliment de la table Ciqual 2025 (ANSES, Licence Ouverte Etalab 2.0). */
data class Aliment(val code: Int, val nom: String, val glucidesPour100g: Double) {
    fun glucides(grammes: Double): Double = grammes * glucidesPour100g / 100.0
}

/** Recherche tolérante dans la table locale : « paquet de chips », « un coca », « bières ». */
class BaseAliments(aliments: List<Aliment>) {
    private val index = aliments.map { it to Texte.mots(it.nom).toSet() }

    private val parCode = aliments.associateBy { it.code }

    val taille: Int get() = index.size

    fun trouver(code: Int): Aliment? = parCode[code]

    /** Meilleures correspondances d'abord ; vide si aucun mot ne correspond. */
    fun rechercher(texte: String, max: Int = 3): List<Aliment> {
        val dit = " ${Texte.normaliser(texte)} "
        Boissons.ALIAS.firstOrNull { (expr, _) -> " $expr " in dit || " ${expr}s " in dit }
            ?.let { (_, code) -> trouver(code)?.let { return listOf(it) } }
        val mots = Texte.motsUtiles(texte)
        if (mots.isEmpty()) return emptyList()
        return index
            .map { (aliment, motsNom) -> aliment to mots.count { it in motsNom } }
            .filter { (_, trouves) -> trouves > 0 }
            .sortedWith(
                compareByDescending<Pair<Aliment, Int>> { it.second }
                    .thenByDescending { it.first.code in PREFERES }
                    .thenByDescending { Texte.estGenerique(it.first.nom) }
                    .thenByDescending { Texte.mots(it.first.nom).firstOrNull() in mots }
                    .thenBy { it.first.nom.length },
            )
            .take(max)
            .map { it.first }
    }

    companion object {
        const val FICHIER = "ciqual_glucides.csv"

        /**
         * Codes Ciqual retenus d'office quand la demande est vague : ce que l'on entend d'habitude.
         * 4004 chips de pommes de terre nature, 18018 cola sucré, 7001 pain blanc.
         */
        private val PREFERES = setOf(4004, 18018, 7001)

        /** CSV « code;nom;glucides_100g » avec une ligne d'en-tête. */
        fun depuisCsv(reader: Reader): BaseAliments = BaseAliments(
            reader.readLines().drop(1).filter { it.isNotBlank() }.map { ligne ->
                val (code, nom, glucides) = ligne.split(";")
                Aliment(code.toInt(), nom, glucides.toDouble())
            },
        )
    }
}

internal object Texte {
    /** Mots sans intérêt pour trouver un aliment. */
    private val VIDES = setOf(
        "je", "j", "me", "m", "viens", "vient", "de", "d", "du", "des", "la", "le", "les", "l", "un", "une",
        "et", "a", "au", "aux", "avec", "en", "pour", "sur", "paquet", "sachet", "boite", "verre", "canette",
        "bouteille", "tranche", "part", "morceau", "manger", "mange", "bu", "boire", "pris", "prendre",
        "envoyer", "envoye", "avaler", "avale", "ingurgite", "ai", "vais", "suis", "petit", "grand", "gros",
        "grosse", "petite", "g", "gr", "gramme", "cl", "ml", "kg", "l",
    )

    /** Façons courantes de dire un aliment, vers les mots de la table. Par défaut, un soda est sucré. */
    private val SYNONYMES = mapOf("coca" to listOf("cola", "sucre"), "soda" to listOf("cola", "sucre"))

    /** « zéro », « light » : version sans sucres ajoutés. */
    private val SANS_SUCRE = setOf("zero", "light", "diet")

    /** Entrée par défaut d'une famille : aliment moyen, ou version nature. */
    fun estGenerique(nom: String): Boolean = normaliser(nom).let { "sans precision" in it || " nature" in it }

    fun normaliser(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    /** Mots ramenés au singulier simple (« chips » reste « chips »). */
    fun mots(s: String): List<String> = normaliser(s).split(" ").filter { it.isNotEmpty() }.map(::singulier)

    fun motsUtiles(s: String): List<String> {
        val mots = mots(s).filter { it !in VIDES && it.any(Char::isLetter) && it.length > 1 }
        val sansSucre = mots.any { it in SANS_SUCRE }
        return mots.filter { it !in SANS_SUCRE }.flatMap { mot ->
            val syn = SYNONYMES[mot] ?: listOf(mot)
            if (sansSucre) syn.filter { it != "sucre" } + listOf("sans", "ajoute") else syn
        }.distinct()
    }

    private fun singulier(m: String): String = when {
        m == "chips" || m.length <= 3 -> m
        m.endsWith("x") || m.endsWith("s") -> m.dropLast(1)
        else -> m
    }
}
