package fr.diabetcare.confident.feature.llm

/**
 * Le LLM ne fait que la mise en mots : sa reformulation n'est gardée que si elle reprend
 * exactement les chiffres de la réponse d'origine (glucides, unités, grammes…), sans en ajouter.
 */
object GardeFou {
    private val NOMBRE = Regex("""\d+(?:[.,]\d+)?""")
    private const val LONGUEUR_MAX = 260
    private val MOTS_ALARMISTES = listOf("danger", "urgence", "grave", "alerte", "attention")

    /** Nombres d'un texte, normalisés (virgule décimale), avec leurs répétitions. */
    fun nombres(texte: String): List<String> =
        NOMBRE.findAll(texte).map { it.value.replace('.', ',') }.sorted().toList()

    fun accepte(original: String, reformule: String): Boolean {
        val r = reformule.trim()
        if (r.isEmpty() || r.length > LONGUEUR_MAX) return false
        if (nombres(original) != nombres(r)) return false
        val bas = r.lowercase()
        return MOTS_ALARMISTES.none { it in bas && it !in original.lowercase() }
    }
}
