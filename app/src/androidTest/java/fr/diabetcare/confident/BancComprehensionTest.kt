package fr.diabetcare.confident

import androidx.test.platform.app.InstrumentationRegistry
import fr.diabetcare.confident.feature.llm.GemmaReformulateur
import java.io.File
import java.text.Normalizer
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Banc de compréhension : Gemma doit extraire de phrases libres la liste « aliment ; nombre ».
 * Une phrase est juste si chaque attendu est trouvé (mot-clé dans le nom, même nombre) sans ligne en trop.
 * Résultat dans files/banc_comprehension.tsv de l'app. Ignoré si le modèle n'est pas installé.
 */
class BancComprehensionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Attendu : mot-clé de l'aliment, nombre dit (null si aucun). */
    private class A(val mot: String, val nombre: Double? = null)

    private val cas: List<Pair<String, List<A>>> = listOf(
        "j'ai mangé un paquet de chips" to listOf(A("chips", 1.0)),
        "deux parts de pizza et un coca" to listOf(A("pizza", 2.0), A("coca", 1.0)),
        "je bois une vodka redbull" to listOf(A("vodka", 1.0)),
        "un sky coca s'il te plait" to listOf(A("coca", 1.0)),
        "trois bières" to listOf(A("biere", 3.0)),
        "une despé et des chips" to listOf(A("desp", 1.0), A("chips")),
        "j'ai pris 200 g de pâtes" to listOf(A("pate", 200.0)),
        "un croissant et un café" to listOf(A("croissant", 1.0), A("cafe", 1.0)),
        "une pomme" to listOf(A("pomme", 1.0)),
        "un kebab frites" to listOf(A("kebab", 1.0), A("frite")),
        "je viens de manger un big mac" to listOf(A("mac", 1.0)),
        "deux jagerbombs" to listOf(A("jager", 2.0)),
        "une pinte de blonde" to listOf(A("blonde", 1.0)),
        "un verre de vin rouge" to listOf(A("vin", 1.0)),
        "une banane et un yaourt" to listOf(A("banane", 1.0), A("yaourt", 1.0)),
        "un mojito" to listOf(A("mojito", 1.0)),
        "trois cookies" to listOf(A("cookie", 3.0)),
        "un sandwich jambon beurre" to listOf(A("sandwich", 1.0)),
        "150 g de riz et du poulet" to listOf(A("riz", 150.0), A("poulet")),
        "une crêpe au nutella" to listOf(A("crepe", 1.0)),
        "deux tranches de pain" to listOf(A("pain", 2.0)),
        "un jus d'orange" to listOf(A("orange", 1.0)),
        "un tacos" to listOf(A("tacos", 1.0)),
        "un bol de céréales avec du lait" to listOf(A("cereale", 1.0), A("lait")),
        "un pain au chocolat" to listOf(A("pain au chocolat", 1.0)),
        "une canette de red bull" to listOf(A("red bull", 1.0)),
        "un ricard" to listOf(A("ricard", 1.0)),
        "quatre shots de tequila" to listOf(A("tequila", 4.0)),
        "un burger et des frites" to listOf(A("burger", 1.0), A("frite")),
        "une part de gâteau au chocolat" to listOf(A("gateau", 1.0)),
        "un mcflurry" to listOf(A("mcflurry", 1.0)),
        "j'ai grignoté une poignée de cacahuètes" to listOf(A("cacahuete", 1.0)),
        "deux gaufres" to listOf(A("gaufre", 2.0)),
        "un coca zéro" to listOf(A("coca", 1.0)),
        "un whisky coca et une pizza" to listOf(A("whisky", 1.0), A("pizza", 1.0)),
        "une assiette de lasagnes" to listOf(A("lasagne", 1.0)),
        "un smoothie mangue" to listOf(A("smoothie", 1.0)),
        "trois carrés de chocolat" to listOf(A("chocolat", 3.0)),
        "une barre de céréales" to listOf(A("barre", 1.0)),
        "un panaché" to listOf(A("panache", 1.0)),
        "un ice tea" to listOf(A("ice tea", 1.0)),
        "deux spritz" to listOf(A("spritz", 2.0)),
        "une salade de fruits" to listOf(A("salade", 1.0)),
        "50 cl de coca" to listOf(A("coca", 50.0)),
        "un hot dog" to listOf(A("hot dog", 1.0)),
        "des sushis, une dizaine" to listOf(A("sushi", 10.0)),
        "un donut" to listOf(A("donut", 1.0)),
        "une compote" to listOf(A("compote", 1.0)),
        "un pastis et des olives" to listOf(A("pastis", 1.0), A("olive")),
        "un éclair au café" to listOf(A("eclair", 1.0)),
        "j'ai bu un oasis" to listOf(A("oasis", 1.0)),
        "une baguette entière" to listOf(A("baguette", 1.0)),
        "deux madeleines et un thé" to listOf(A("madeleine", 2.0), A("the", 1.0)),
        "un gin tonic" to listOf(A("gin", 1.0)),
        "une raclette" to listOf(A("raclette", 1.0)),
        "un muffin myrtille" to listOf(A("muffin", 1.0)),
        "une tartine de confiture" to listOf(A("confiture", 1.0)),
        "un fanta" to listOf(A("fanta", 1.0)),
        "un bounty et un twix" to listOf(A("bounty", 1.0), A("twix", 1.0)),
        "une tranche de pastèque" to listOf(A("pasteque", 1.0)),
    )

    @Test
    fun mesurer() = runBlocking {
        assumeTrue(File(context.filesDir, GemmaReformulateur.FICHIER_MODELE).isFile)
        val gemma = GemmaReformulateur(context, CONSIGNE_EXTRACTION)
        var justes = 0
        val lignes = cas.map { (phrase, attendus) ->
            val debut = System.currentTimeMillis()
            val sortie = gemma.brut(phrase).orEmpty()
            val ms = System.currentTimeMillis() - debut
            val ok = juste(sortie, attendus)
            if (ok) justes++
            listOf(phrase, sortie.replace('\n', '|'), if (ok) "oui" else "non", ms.toString()).joinToString("\t")
        }
        File(context.filesDir, "banc_comprehension.tsv")
            .writeText("phrase\tsortie\tjuste\tms\n" + lignes.joinToString("\n") + "\n# justes : $justes / ${cas.size}\n")
    }

    private fun juste(sortie: String, attendus: List<A>): Boolean {
        val items = sortie.lines().map { it.trim().trimStart('-', '*', ' ') }.filter { ';' in it }.map { l ->
            val (nom, nb) = l.split(';').let { it[0] to it.getOrElse(1) { "" } }
            norm(nom) to nb.trim().replace(',', '.').toDoubleOrNull()
        }
        if (items.size != attendus.size) return false
        return attendus.all { a -> items.any { (nom, nb) -> norm(a.mot) in nom && nb == a.nombre } }
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace(Regex("s\\b"), "").trim()

    private companion object {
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
    }
}
