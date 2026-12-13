package fr.diabetcare.confident

import androidx.test.platform.app.InstrumentationRegistry
import fr.diabetcare.confident.feature.assistant.Redaction
import fr.diabetcare.confident.feature.context.Evenement
import fr.diabetcare.confident.feature.dose.ResultatDose
import fr.diabetcare.confident.feature.llm.GardeFou
import fr.diabetcare.confident.feature.llm.GemmaReformulateur
import fr.diabetcare.confident.feature.meal.BaseAliments
import fr.diabetcare.confident.feature.meal.Portions
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Banc de mesure de Gemma : de vraies phrases de l'assistant (Redaction, aliments de la base embarquée,
 * réglages fictifs) passent dans le modèle. Résultat dans files/banc_gemma.tsv de l'app :
 * phrase, sortie brute, acceptée par le GardeFou, durée. Ignoré si le modèle n'est pas installé.
 */
class BancGemmaTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun mesurer() = runBlocking {
        assumeTrue(File(context.filesDir, GemmaReformulateur.FICHIER_MODELE).isFile)
        val gemma = GemmaReformulateur(context)
        val lignes = phrases().map { phrase ->
            val debut = System.currentTimeMillis()
            val sortie = gemma.brut(phrase).orEmpty()
            val ms = System.currentTimeMillis() - debut
            val ok = GardeFou.accepte(phrase, sortie) && ms <= GemmaReformulateur.DELAI_MAX_MS
            listOf(phrase, sortie, if (ok) "oui" else "non", ms.toString()).joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }
        }
        File(context.filesDir, "banc_gemma.tsv").writeText("phrase\tsortie\tgardee\tms\n" + lignes.joinToString("\n"))
    }

    private fun phrases(): List<String> {
        val base = listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_BOISSONS)
            .map { f -> context.assets.open(f).reader().use(BaseAliments::lireCsv) }
        val hasard = Random(42)
        val aliments = base[0].filter { it.glucidesPour100g > 5 }.shuffled(hasard).take(25) +
            base[1].shuffled(hasard).take(15)
        val r = Redaction(hasard)
        val parAliment = aliments.flatMap { a ->
            val portion = Portions.suggerer(a, a.nom)
            val grammes = portion?.grammes ?: 150.0
            val glucides = a.glucides(grammes).roundToInt()
            listOf(
                r.demanderPoids(a, portion),
                r.repas(a, grammes, glucides, estimation(glucides), 20.0),
            )
        }
        val fixes = listOf(
            r.inconnu(), r.inconnu(), r.hypo(62), r.pasEncoreDHabitude(), r.repas(),
            r.evenements(setOf(Evenement.SPORT)), r.evenements(setOf(Evenement.SOIREE)),
            r.evenements(setOf(Evenement.SPORT, Evenement.SOIREE)),
            r.grignotage(), r.grignotage(), r.grignotage(), r.alcool(true), r.alcool(false),
        )
        val divers = aliments.take(10).flatMap { a ->
            listOf(r.demanderPoidsCommeAvant(a, 120.0), r.glucidesSeuls(a, 120.0, a.glucides(120.0).roundToInt()), r.poidsIncompris(a, null))
        }
        return parAliment + fixes + divers
    }

    /** Réglages fictifs : ratio 10 g/U, plafond à 20 U. */
    private fun estimation(glucides: Int): ResultatDose.Estimation {
        val u = (glucides / 10.0 * 20).roundToInt() / 20.0
        return ResultatDose.Estimation(u, 0.0, minOf(u, 20.0), u > 20.0, null)
    }
}
