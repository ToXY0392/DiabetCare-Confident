package fr.diabetcare.confident.feature.pdmscan

import fr.diabetcare.confident.core.model.Segment

/**
 * Extrait des valeurs candidates du texte lu par l'OCR sur un écran de réglage Omnipod 5.
 * Volontairement tolérant : le résultat est toujours présenté à l'utilisateur, qui corrige et valide.
 * Les nombres sont rendus tels quels, dans l'unité affichée par le PDM.
 */
object AnalyseurTextePdm {
    private const val HEURE = """(minuit|midi|\d{1,2}(?:[:h.]\d{2})?\s*(?:am|pm)?)"""
    private val PLAGE = Regex("""$HEURE\s*(?:-|–|—|à|to)\s*$HEURE""", RegexOption.IGNORE_CASE)
    private val NOMBRE = Regex("""\d+(?:[.,]\d+)?""")

    /**
     * Segments « début – fin  valeur ». Valeur sur la même ligne, sinon sur la ligne suivante.
     * Dernier nombre de la ligne : « 1 U pour 12 g » donne 12.
     */
    fun segments(texte: String): List<Segment> {
        val lignes = corrigerZeros(texte).lines().map { it.trim() }.filter { it.isNotEmpty() }
        val trouves = mutableListOf<Segment>()
        for ((i, ligne) in lignes.withIndex()) {
            val plage = PLAGE.find(ligne) ?: continue
            val debut = minutes(plage.groupValues[1]) ?: continue
            val valeur = dernierNombre(ligne.substring(plage.range.last + 1))
                ?: lignes.getOrNull(i + 1)?.takeIf { PLAGE.find(it) == null }?.let(::dernierNombre)
                ?: continue
            if (trouves.none { it.debutMinutes == debut }) trouves += Segment(debut, valeur)
        }
        return trouves.sortedBy { it.debutMinutes }
    }

    /** Libellés de l'écran « Bolus » de l'Omnipod 5 (Réglages > Bolus), en minuscules sans accents. */
    private val LIBELLES_BOLUS = listOf(
        Champ.CORRIGER_AU_DESSUS_DE to "corriger si superieur",
        Champ.GLYCEMIE_CIBLE to "glucose cible",
        Champ.RATIO_IG to "rapport insuline",
        Champ.FACTEUR_CORRECTION to "facteur de correction",
        Champ.DUREE_ACTION to "duree d'action",
    )

    /**
     * Écran « Bolus » en une photo : chaque libellé est suivi de sa valeur, sur la même ligne
     * (« Glucose Cible 110 mg/dL ») ou sur la suivante (« Rapport Insuline/Glucides » puis « 11 g de glucides »).
     */
    fun ecranBolus(texte: String): Map<Champ, Double> {
        val lignes = corrigerZeros(texte).lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalisees = lignes.map(::normaliser)
        val trouves = mutableMapOf<Champ, Double>()
        for ((i, ligne) in normalisees.withIndex()) {
            // Titre de section « Glucose Cible et Corriger si Supérieur à » : deux libellés, pas de valeur.
            val champs = LIBELLES_BOLUS.filter { it.second in ligne }
            if (champs.size != 1) continue
            val (champ, libelle) = champs.single()
            val valeur = premierNombre(ligne.substringAfter(libelle))
                ?: normalisees.getOrNull(i + 1)?.takeIf { suivante -> LIBELLES_BOLUS.none { it.second in suivante } }
                    ?.let(::premierNombre)
                ?: continue
            trouves.putIfAbsent(champ, valeur)
        }
        return trouves
    }

    /** La reconnaissance confond le zéro et la lettre O : « 11O » vaut 110. */
    private fun corrigerZeros(texte: String) = texte.replace(Regex("""(?<=\d)[Oo]+(?![\p{L}])""")) { "0".repeat(it.value.length) }

    private fun normaliser(texte: String) = java.text.Normalizer.normalize(texte.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("""\p{M}"""), "").replace('’', '\'')

    /** Valeur unique (durée d'action, bolus maximum) : premier nombre hors heures. */
    fun valeurUnique(texte: String): Double? =
        corrigerZeros(texte).lines().firstNotNullOfOrNull { ligne ->
            premierNombre(PLAGE.replace(ligne, " ").replace(Regex("""\d{1,2}:\d{2}"""), " "))
        }

    private fun premierNombre(texte: String): Double? =
        NOMBRE.find(texte)?.value?.replace(',', '.')?.toDoubleOrNull()

    private fun dernierNombre(texte: String): Double? =
        NOMBRE.findAll(texte).lastOrNull()?.value?.replace(',', '.')?.toDoubleOrNull()

    /** Minutes depuis minuit, ou null si l'heure est illisible. */
    internal fun minutes(heure: String): Int? {
        val h = heure.trim().lowercase()
        if (h == "minuit") return 0
        if (h == "midi") return 12 * 60
        val m = Regex("""(\d{1,2})(?:[:h.](\d{2}))?\s*(am|pm)?""").matchEntire(h) ?: return null
        var heures = m.groupValues[1].toInt()
        val mins = m.groupValues[2].ifEmpty { "0" }.toInt()
        when (m.groupValues[3]) {
            "am" -> if (heures == 12) heures = 0
            "pm" -> if (heures != 12) heures += 12
        }
        if (heures == 24 && mins == 0) heures = 0
        return if (heures in 0..23 && mins in 0..59) heures * 60 + mins else null
    }
}
