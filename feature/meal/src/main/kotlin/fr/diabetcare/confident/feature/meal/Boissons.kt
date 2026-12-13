package fr.diabetcare.confident.feature.meal

/**
 * Boissons alcoolisées de la table Ciqual. Les cocktails absents de Ciqual sont rattachés à l'entrée
 * la plus proche (ordre de grandeur, jamais de valeur inventée).
 */
object Boissons {
    /** Codes Ciqual des boissons alcoolisées (hors versions sans alcool et alcools cuisinés). */
    private val ALCOOLS = setOf(
        1000, 1001, 1002, 1003, 1004, 1005, 1006, 1007, 1008, 1010, 1012, 1013, 1017, 1018, 1019, 1022, 1023, 1024,
        5000, 5001, 5002, 5003, 5004, 5006, 5007, 5008, 5009, 5010, 5011, 5020, 5021, 5022,
        5201, 5207, 5209, 5210, 5214, 5215, 5216,
    )
    private val BIERES_CIDRES = setOf(5000, 5001, 5002, 5003, 5004, 5006, 5007, 5008, 5009, 5010, 5011, 5020, 5021, 5022)
    private val VINS = setOf(1006, 1007, 1018, 1019, 5201, 5207, 5209, 5210, 5214, 5215, 5216)
    private val COCKTAILS = setOf(1010, 1012, 1013, 1017, 1022)

    /** Au-delà, la boisson apporte assez de sucre pour pouvoir aussi faire monter la glycémie. */
    private const val SUCRE_G_100G = 3.0

    /** Façons de dire → code Ciqual. Les expressions longues d'abord. */
    internal val ALIAS: List<Pair<String, Int>> = listOf(
        "whisky coca" to 1013, "rhum coca" to 1012, "cuba libre" to 1012, "pina colada" to 1012,
        "ti punch" to 1022, "vin blanc" to 5215, "vin rouge" to 5214, "vin rose" to 5216,
        "biere blanche" to 5009, "biere brune" to 5000, "biere sans alcool" to 5030,
        "mojito" to 1012, "daiquiri" to 1012, "caipirinha" to 1012, "planteur" to 1022, "punch" to 1022,
        "spritz" to 1007, "martini" to 1007, "vermouth" to 1007, "porto" to 1006, "muscat" to 1006,
        "ricard" to 1010, "pastis" to 1010, "cocktail" to 1012, "tequila" to 1023, "cognac" to 1023,
        "armagnac" to 1023, "shot" to 1008, "amaretto" to 1003, "limoncello" to 1003, "baileys" to 1003,
        "get 27" to 1003, "biere" to 5001, "pinte" to 5001, "un demi" to 5001, "vin" to 5210,
    )

    /** Liste des boissons : d'après ses ingrédients ; sinon, codes Ciqual. */
    fun estAlcool(a: Aliment) = a.alcool ?: (a.code in ALCOOLS)

    private val DEBUTS_BOISSON = listOf(
        "boisson", "cola", "limonade", "jus ", "nectar", "soda", "sirop", "eau ", "cocktail", "panache",
    )

    /** Se boit : on en parle en cl, pas en grammes. */
    fun estBoisson(a: Aliment) = a.boisson || estAlcool(a) || Texte.normaliser(a.nom).let { n -> DEBUTS_BOISSON.any { n.startsWith(it) } } ||
        a.code == 5030 || a.code == 5029

    fun estSucree(a: Aliment) = estAlcool(a) && a.glucidesPour100g >= SUCRE_G_100G

    /**
     * Liste des boissons : dose de la recette sourcée (une pinte reste 50 cl).
     * Sinon, dose habituelle de bar (ordre de grandeur). Toujours à confirmer par l'utilisateur.
     */
    fun portion(a: Aliment, dit: String): Portion? = a.portionMl?.let {
        if ("pinte" in dit) Portion("une pinte", 500.0) else Portion("un verre", it)
    } ?: when (a.code) {
        in BIERES_CIDRES -> when {
            "pinte" in dit -> Portion("une pinte", 500.0)
            "canette" in dit || "bouteille" in dit -> Portion("une canette ou une bouteille", 330.0)
            else -> Portion("un demi", 250.0)
        }
        in VINS -> if ("bouteille" in dit) Portion("une bouteille", 750.0) else Portion("un verre", 100.0)
        in COCKTAILS -> Portion("un verre", 200.0)
        in ALCOOLS -> Portion("un verre (dose de bar)", 40.0)
        else -> null
    }
}
