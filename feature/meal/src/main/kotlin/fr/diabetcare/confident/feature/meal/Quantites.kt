package fr.diabetcare.confident.feature.meal

/** Quantités dites en conversation : « 150 g », « 33 cl », « 1,5 l », ou un nombre seul (grammes). */
object Quantites {
    private val AVEC_UNITE = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|grammes?|gr|g|cl|ml|l)\b""", RegexOption.IGNORE_CASE)
    private val NOMBRE_SEUL = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*$""")

    /** Grammes (liquides : 1 ml ≈ 1 g), ou null si aucune quantité n'est dite. */
    fun grammes(texte: String): Double? {
        AVEC_UNITE.find(texte)?.let { m ->
            val n = nombre(m.groupValues[1])
            return when (m.groupValues[2].lowercase()) {
                "kg", "l" -> n * 1000
                "cl" -> n * 10
                else -> n
            }
        }
        return NOMBRE_SEUL.find(texte)?.let { nombre(it.groupValues[1]) }
    }

    private fun nombre(s: String) = s.replace(',', '.').toDouble()
}

/** Portion courante proposée quand le poids n'est pas dit. L'utilisateur peut toujours corriger. */
data class Portion(val libelle: String, val grammes: Double)

object Portions {
    /** Ordre de grandeur des formats du commerce, à confirmer par l'utilisateur. */
    fun suggerer(aliment: Aliment, texte: String): Portion? {
        val nom = Texte.normaliser(aliment.nom)
        val dit = Texte.normaliser(texte)
        Boissons.portion(aliment, dit)?.let { return it }
        return when {
            "chips" in nom -> if ("grand" in dit || "gros" in dit) Portion("un grand paquet", 150.0)
            else Portion("un petit paquet", 45.0)
            listOf("cola", "limonade", "boisson gazeuse", "biere", "jus").any { it in nom } ->
                when {
                    "verre" in dit -> Portion("un verre", 250.0)
                    "bouteille" in dit -> Portion("une bouteille", 500.0)
                    else -> Portion("une canette", 330.0)
                }
            else -> null
        }
    }
}
