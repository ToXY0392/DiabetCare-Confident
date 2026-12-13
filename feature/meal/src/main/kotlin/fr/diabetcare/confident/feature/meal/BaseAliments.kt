package fr.diabetcare.confident.feature.meal

import java.io.Reader
import java.text.Normalizer

/**
 * Aliment de la table Ciqual 2025 (ANSES, Licence Ouverte Etalab 2.0), ou produit de marque Open Food Facts
 * (ODbL, code ≥ [BaseAliments.DEBUT_MARQUES]). [boisson] : renseigné pour les produits de marque.
 * Liste des boissons ([BaseAliments.FICHIER_BOISSONS]) : [alcool], [portionMl] (dose de la recette) et
 * [variantes] (façons de la dire, normalisées).
 */
data class Aliment(
    val code: Int,
    val nom: String,
    val glucidesPour100g: Double,
    val boisson: Boolean = false,
    val alcool: Boolean? = null,
    val portionMl: Double? = null,
    val variantes: List<String> = emptyList(),
) {
    fun glucides(grammes: Double): Double = grammes * glucidesPour100g / 100.0
    val deMarque: Boolean get() = code >= BaseAliments.DEBUT_MARQUES
}

/** Recherche tolérante dans la table locale : « paquet de chips », « un coca », « bières ». */
class BaseAliments(aliments: List<Aliment>) {
    private val index = aliments.map { it to Texte.mots(it.nom).toSet() }

    private val parCode = aliments.associateBy { it.code }

    /** Variantes des boissons, les plus longues d'abord : « vodka red bull » passe avant « vodka ». */
    private val variantes = aliments.flatMap { a -> a.variantes.map { it to a } }.sortedByDescending { it.first.length }

    val taille: Int get() = index.size

    fun trouver(code: Int): Aliment? = parCode[code]

    /** Meilleures correspondances d'abord ; vide si aucun mot ne correspond. */
    fun rechercher(texte: String, max: Int = 3): List<Aliment> {
        val dit = " ${Texte.normaliser(texte)} "
        variantes.firstOrNull { (v, _) -> " $v " in dit || " ${v}s " in dit }?.let { return listOf(it.second) }
        Boissons.ALIAS.firstOrNull { (expr, _) -> " $expr " in dit || " ${expr}s " in dit }
            ?.let { (_, code) -> trouver(code)?.let { return listOf(it) } }
        val mots = Texte.motsUtiles(texte)
        if (mots.isEmpty()) return emptyList()
        return index
            .map { (aliment, motsNom) -> aliment to mots.count { it in motsNom } }
            .filter { (_, trouves) -> trouves > 0 }
            .sortedWith(
                compareByDescending<Pair<Aliment, Int>> { it.second }
                    // À égalité, l'aliment générique Ciqual passe avant un produit de marque.
                    .thenBy { it.first.deMarque }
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

        /** Produits vendus en France, extrait d'Open Food Facts (ODbL), « code;nom;glucides_100g;boisson ». */
        const val FICHIER_MARQUES = "off_glucides.csv"

        /** Boissons, cocktails et mélanges sourcés, « code;nom;glucides_100g;boisson;alcool;portion_ml;variantes ». */
        const val FICHIER_BOISSONS = "boissons_glucides.csv"

        /** Codes des produits de marque : au-delà des codes Ciqual. */
        const val DEBUT_MARQUES = 100_000

        /**
         * Codes Ciqual retenus d'office quand la demande est vague : ce que l'on entend d'habitude.
         * 4004 chips de pommes de terre nature, 18018 cola sucré, 7001 pain blanc.
         * Féculents : cuits, comme on les mange (9811 pâtes, 9104 riz blanc, 9683 semoule, 20360 lentilles).
         */
        private val PREFERES = setOf(4004, 18018, 7001, 9811, 9104, 9683, 20360)

        /** CSV « code;nom;glucides_100g[;boisson[;alcool;portion_ml;variantes]] » avec une ligne d'en-tête. */
        fun depuisCsv(reader: Reader): BaseAliments = BaseAliments(lireCsv(reader))

        fun lireCsv(reader: Reader): List<Aliment> =
            reader.readLines().drop(1).filter { it.isNotBlank() }.map { ligne ->
                val champs = ligne.split(";")
                Aliment(
                    champs[0].toInt(), champs[1], champs[2].toDouble(), champs.getOrNull(3) == "1",
                    alcool = champs.getOrNull(4)?.let { it == "1" },
                    portionMl = champs.getOrNull(5)?.toDoubleOrNull(),
                    variantes = champs.getOrNull(6)?.split("|")?.filter { it.isNotBlank() }.orEmpty(),
                )
            }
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
    private val SYNONYMES = mapOf(
        "coca" to listOf("cola", "sucre"), "soda" to listOf("cola", "sucre"), "redbull" to listOf("red", "bull"),
    )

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
