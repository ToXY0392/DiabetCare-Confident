package fr.diabetcare.confident.feature.llm

import kotlinx.coroutines.withTimeoutOrNull

/** Un aliment ou une boisson dit dans une phrase, avec la quantité dite (null si aucune). */
data class Element(val nom: String, val nombre: Double?)

/** Découpe une phrase libre en éléments. null : pas compris, l'app garde son analyseur. */
fun interface Comprehension {
    suspend fun decouper(phrase: String): List<Element>?

    companion object {
        /** Sans modèle : l'analyseur de l'app fait seul. */
        val AUCUNE = Comprehension { null }
    }
}

/** Gemma découpe la phrase ; l'app vérifie ensuite chaque élément dans sa base. */
class GemmaComprehension(private val moteur: MoteurGemma) : Comprehension {
    override suspend fun decouper(phrase: String): List<Element>? =
        withTimeoutOrNull(DELAI_MAX_MS) { moteur.generer(CONSIGNE_EXTRACTION, phrase) }?.let(::lireElements)

    companion object {
        const val DELAI_MAX_MS = 8_000L
    }
}

/** Lignes « nom ; nombre » renvoyées par le modèle ; null si aucune ligne valable. */
fun lireElements(sortie: String): List<Element>? = sortie.lines()
    .map { it.trim().trimStart('-', '*', '•', ' ') }
    .filter { ';' in it }
    .mapNotNull { ligne ->
        val nom = ligne.substringBefore(';').trim()
        val nombre = ligne.substringAfter(';').trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
        if (nom.isEmpty()) null else Element(nom, nombre)
    }
    .takeIf { it.isNotEmpty() }

/** Consigne mesurée sur le banc de compréhension (57/60 sur émulateur). */
const val CONSIGNE_EXTRACTION = """Tu extrais ce qu'une personne a mangé ou bu, à partir de sa phrase.
Réponds uniquement par une ligne par aliment ou boisson, au format : nom ; nombre
- nom : l'aliment ou la boisson, en français, sans la quantité.
- nombre : la quantité dite (un = 1, deux = 2, 200 g = 200, 50 cl = 50). Rien après le point-virgule si aucune quantité n'est dite.
- « des », « du », « de la » ne sont pas une quantité : rien après le point-virgule.
- Une poignée, un bol, une assiette, une part comptent pour 1.
- Un plat compte pour une seule ligne, avec son nom entier : un cocktail (vodka red bull), un sandwich avec sa garniture,
  un dessert ou une tartine avec ce qu'il y a dessus. Ne le découpe jamais en ingrédients.
- Une quantité ne vaut que pour l'aliment qui la suit.
Aucun autre texte.

Exemples :
Phrase : deux crêpes et un coca
crêpe ; 2
coca ; 1

Phrase : un croque monsieur et des chips
croque monsieur ; 1
chips ;

Phrase : 100 g de semoule et des merguez
semoule ; 100
merguez ;

Phrase : une tarte aux pommes
tarte aux pommes ; 1

Phrase : une poignée d'amandes
amandes ; 1"""
