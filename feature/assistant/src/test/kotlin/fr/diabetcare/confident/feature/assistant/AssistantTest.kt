package fr.diabetcare.confident.feature.assistant

import fr.diabetcare.confident.core.model.Habitudes
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import fr.diabetcare.confident.feature.meal.BaseAliments
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valeurs fictives uniquement. */
class AssistantTest {
    private val base = File("../meal/src/main/assets/${BaseAliments.FICHIER}").reader().use(BaseAliments::depuisCsv)

    private val parametres = ParametresPdm(
        unite = UniteGlycemie.MG_DL,
        ratioIG = listOf(Segment(0, 12.0)),
        facteurCorrection = listOf(Segment(0, 50.0)),
        glycemieCible = listOf(Segment(0, 120.0)),
        corrigerAuDessusDe = listOf(Segment(0, 150.0)),
        dureeActionInsulineHeures = 3.0,
        bolusMaxU = 10.0,
        source = SourceParametres.MANUEL,
        valideLeEpochMs = 0,
    )
    private val soiree = Contexte(parametres, glycemieMgDl = 140, minuteDuJour = 22 * 60)

    private fun assistant(graine: Int = 1) = Assistant(base, Redaction(Random(graine)))

    @Test
    fun entreesAccueil_grignotageEtRepas_posentUneQuestion() {
        val a = assistant()
        val g = a.repondre("Grignotage", soiree)
        assertTrue(g, g.endsWith("?"))
        assertEquals("Qu'est-ce qu'il y a au menu ? Décris-moi ton assiette, même en gros.", a.repondre("Repas", soiree))
        // Puis la conversation continue normalement.
        assertTrue(a.repondre("des chips", soiree).contains("?"))
    }

    @Test
    fun motRepasDansUnePhrase_neDeclenchePasLaQuestion() {
        val r = assistant().repondre("un repas de pâtes 250 g", soiree)
        assertFalse(r, r.startsWith("Qu'est-ce qu'il y a au menu"))
    }

    private fun verifierTon(message: String) {
        assertTrue("trop long (${message.length}) : $message", message.length <= 260)
        listOf("danger", "urgence", "grave", "alerte", "attention").forEach {
            assertFalse("mot alarmiste « $it » : $message", it in message.lowercase())
        }
    }

    @Test
    fun scenarioChips_poidsDemandePuisBilan() {
        val a = assistant()
        val question = a.repondre("je viens de m'envoyer un paquet de chips", soiree)
        assertTrue(question, "45 g" in question)
        verifierTon(question)

        // 150 g × 51 g/100 g = 76,5 → 77 g ; 77 / 12 = 6,42 → 6,4 U (arrondi au 0,05 vers le bas).
        val bilan = a.repondre("150", soiree)
        assertTrue(bilan, "77 g de glucides" in bilan)
        assertTrue(bilan, "6,4 U" in bilan)
        assertTrue("gros bolus : pas de commentaire sur la taille — $bilan", "beaucoup" !in bilan && "inquiét" !in bilan)
        verifierTon(bilan)
    }

    @Test
    fun portionAcceptee() {
        val a = assistant()
        a.repondre("un paquet de chips", soiree)
        // 45 g × 0,51 = 22,95 → 23 g ; 23 / 12 = 1,92 → 1,9 U.
        val bilan = a.repondre("oui", soiree)
        assertTrue(bilan, "23 g de glucides" in bilan && "1,9 U" in bilan)
        verifierTon(bilan)
    }

    @Test
    fun poidsDansLaPhrase_bilanDirect() {
        val bilan = assistant().repondre("un coca de 33 cl", soiree)
        assertTrue(bilan, "33 g de glucides" in bilan)
        verifierTon(bilan)
    }

    @Test
    fun boissonDeLaListe_pasDeQuestionSurLaQuantite() {
        val avecBoissons = BaseAliments(
            listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_BOISSONS)
                .flatMap { File("../meal/src/main/assets/$it").reader().use(BaseAliments::lireCsv) },
        )
        val reponse = Assistant(avecBoissons, Redaction(Random(1))).repondre("je bois un vodka redbull", soiree)
        // Vodka 4 cl + Red Bull 25 cl (11 g/100) = 27,5 g, arrondi à 27 : bilan direct, sans demander de quantité.
        assertTrue(reponse, "27 g de glucides" in reponse)
        assertTrue(reponse, "pour ce verre" in reponse)
        assertTrue(reponse, reponse.startsWith("Un verre de vodka red bull"))
        verifierTon(reponse)
    }

    @Test
    fun cocktailACompleter_pasDeVolumeInvente() {
        val avecBoissons = BaseAliments(
            listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_BOISSONS)
                .flatMap { File("../meal/src/main/assets/$it").reader().use(BaseAliments::lireCsv) },
        )
        // Mojito IBA : eau gazeuse « compléter », sans dose : on dit « un verre », jamais « 6,5 cl ».
        val reponse = Assistant(avecBoissons, Redaction(Random(1))).repondre("je bois un mojito", soiree)
        assertTrue(reponse, reponse.startsWith("Un verre de mojito"))
        assertTrue(reponse, " cl" !in reponse)
    }

    @Test
    fun poidsIncompris_redemande() {
        val a = assistant()
        a.repondre("un croissant", soiree)
        val relance = a.repondre("euh je sais pas", soiree)
        assertTrue(relance, "grammes" in relance)
        assertTrue("une fois le poids donné, bilan", "glucides" in a.repondre("60 g", soiree))
    }

    @Test
    fun hypo_pasDeBolus() {
        val m = assistant().repondre("150 g de chips", soiree.copy(glycemieMgDl = 62))
        assertTrue(m, "pas de bolus" in m && "62 mg/dL" in m)
        verifierTon(m)
    }

    @Test
    fun sansReglages_glucidesSeuls() {
        val m = assistant().repondre("150 g de chips", soiree.copy(parametres = null))
        assertTrue(m, "77 g de glucides" in m && "réglages" in m)
        assertFalse(m, " U " in m)
    }

    @Test
    fun plafondBolusMax() {
        val m = assistant().repondre("400 g de chips", soiree)
        assertTrue(m, "bolus maximum" in m)
        verifierTon(m)
    }

    @Test
    fun alimentInconnu() {
        val m = assistant().repondre("zorglub", soiree)
        assertTrue(m, "autrement" in m || "autre mot" in m)
    }

    @Test
    fun petitRepas_rassure() {
        val m = assistant().repondre("un coca zéro", soiree)
        verifierTon(m)
        val bilan = assistant().repondre("33 cl de coca zéro", soiree)
        assertTrue(bilan, "peu" in bilan)
    }

    @Test
    fun toutesLesVariantes_restentCourtesEtCalmes() {
        repeat(20) { graine ->
            val a = assistant(graine)
            verifierTon(a.repondre("un paquet de chips", soiree))
            verifierTon(a.repondre("150", soiree))
            verifierTon(assistant(graine).repondre("zorglub", soiree))
            verifierTon(assistant(graine).repondre("20 g de chips", soiree))
        }
    }

    private val chipsHabituelles = Habitudes(derniersPoids = mapOf(4004 to 150.0), habituel = 4004)

    @Test
    fun dejaMange_proposeLeDernierPoids() {
        val a = assistant()
        val question = a.repondre("des chips", soiree.copy(habitudes = chipsHabituelles))
        assertTrue(question, "150 g" in question)
        verifierTon(question)
        assertTrue("« pareil » reprend 150 g", "77 g de glucides" in a.repondre("pareil", soiree))
    }

    @Test
    fun dejaMange_autrePoidsAccepte() {
        val a = assistant()
        a.repondre("des chips", soiree.copy(habitudes = chipsHabituelles))
        assertTrue("45 g × 0,51 → 23 g", "23 g de glucides" in a.repondre("45 g", soiree))
    }

    @Test
    fun commeDHab_bilanDirect() {
        val m = assistant().repondre("comme d'hab", soiree.copy(habitudes = chipsHabituelles))
        assertTrue(m, "77 g de glucides" in m)
    }

    @Test
    fun commeDHab_sansHistorique() {
        val m = assistant().repondre("comme d'habitude", soiree)
        assertTrue(m, "habitudes" in m)
        verifierTon(m)
    }

    @Test
    fun repasChiffre_estNote() {
        val notes = mutableListOf<Triple<Int, Double, Int>>()
        val a = Assistant(base, Redaction(Random(1)), noterRepas = { al, g, gl -> notes += Triple(al.code, g, gl) })
        a.repondre("150 g de chips", soiree)
        a.repondre("zorglub", soiree)
        assertEquals(listOf(Triple(4004, 150.0, 77)), notes)
    }

    @Test
    fun sportAnnonce_modeActivite_sansSuiteSurLesRepas() {
        val a = assistant()
        val m = a.repondre("je vais au foot ce soir", soiree)
        assertTrue(m, "mode Activité" in m)
        verifierTon(m)
        assertFalse("le repas suivant ne parle pas du sport", "sport" in a.repondre("100 g de pain", soiree))
    }

    @Test
    fun soireeAnnoncee_rappelAlcoolSansSurveillanceNocturne() {
        val m = assistant().repondre("je sors ce soir", soiree)
        assertTrue(m, "baisser" in m && "monter" in m)
        assertFalse("pas de « surveille cette nuit »", "nuit" in m.lowercase())
    }

    @Test
    fun suggestionOnFaitLaFete_reponseSoiree() {
        val m = assistant().repondre("on fait la fête ce soir", soiree)
        assertTrue(m, "baisser" in m && "monter" in m)
    }

    @Test
    fun alcoolSec_rappelHypo() {
        val m = assistant().repondre("4 cl de vodka", soiree)
        assertTrue(m, "alcool peut faire baisser" in m)
        assertFalse(m, "monter" in m)
    }

    @Test
    fun cocktailSucre_hypoEtHyper() {
        val a = assistant()
        val q = a.repondre("un mojito au bar", soiree)
        assertTrue("portion cocktail proposée : $q", "20 cl" in q)
        val m = a.repondre("oui", soiree)
        // 200 g × 7,74 g/100 g ≈ 15 g : on vérifie le message, pas l'arrondi.
        assertTrue(m, "glucides" in m && "baisser" in m && "monter" in m)
    }

    @Test
    fun boissons_enCl_alimentsEnGrammes() {
        val a = assistant()
        val q = a.repondre("une pinte de bière", soiree)
        assertTrue(q, "50 cl" in q && " g." !in q)
        assertTrue("50 cl de bière" in a.repondre("oui", soiree))
        assertTrue("4 cl de vodka" in assistant().repondre("4 cl de vodka", soiree))
        assertTrue("100 g de pain" in assistant().repondre("100 g de pain", soiree))
    }

    @Test
    fun ecran_portionProposeeEtCarteDuBilan() {
        val a = assistant()
        a.repondre("un paquet de chips", soiree)
        assertEquals(45.0, a.portionProposee!!.grammes, 0.0)
        assertEquals("Oui · 45 g", a.reponseRapide)
        assertEquals(null, a.dernierBilan)
        a.repondre("150", soiree)
        assertEquals(null, a.portionProposee)
        assertEquals(Assistant.Bilan(77, 6.4), a.dernierBilan)
        a.repondre("zorglub", soiree)
        assertEquals("pas de carte sans bilan", null, a.dernierBilan)
        assertEquals("peu de glucides : pas de dose sur la carte", null, assistant().also { it.repondre("33 cl de coca zéro", soiree) }.dernierBilan?.insulineU)
    }

    @Test
    fun bouteilleDeCoca_portion500() {
        assertTrue("50 cl" in assistant().repondre("une bouteille de coca", soiree))
    }

    // Phrase découpée par le modèle local (simulé ici par les sorties réelles du banc de compréhension).

    private val avecBoissons by lazy {
        BaseAliments(
            listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_BOISSONS)
                .flatMap { File("../meal/src/main/assets/$it").reader().use(BaseAliments::lireCsv) },
        )
    }

    @Test
    fun plusieursAliments_unSeulBilan() {
        val a = Assistant(avecBoissons, Redaction(Random(1)))
        val r = a.repondre("50 g de pâtes et une canette de coca", soiree, listOf("pâtes" to 50.0, "coca" to 1.0))
        assertTrue(r, r.startsWith("50 g de pâtes"))
        assertTrue(r, " et " in r && "coca" in r && "g de glucides" in r)
        assertTrue(r, "pour ce repas" in r)
        assertFalse(r, a.attendUneQuantite)
        verifierTon(r)
    }

    @Test
    fun nombreDit_rappeleDansLaQuestion() {
        val a = Assistant(avecBoissons, Redaction(Random(1)))
        val question = a.repondre("deux parts de pizza", soiree, listOf("pizza" to 2.0))
        assertTrue(question, "2" in question && "en tout" in question)
    }

    @Test
    fun cocktailDecoupe_estRecolle() {
        val a = Assistant(avecBoissons, Redaction(Random(1)))
        // Pizza sans portion connue : son poids est demandé, puis bilan des deux.
        val question = a.repondre("un whisky coca et une pizza", soiree, listOf("whisky" to 1.0, "coca" to 1.0, "pizza" to 1.0))
        assertTrue(question, "pizza" in question && question.contains("?"))
        val r = a.repondre("100", soiree)
        assertTrue(r, r.lowercase().startsWith("un verre de whisky coca et 100 g de pizza"))
    }

    @Test
    fun elementInconnu_analyseurHabituel() {
        val r = Assistant(avecBoissons, Redaction(Random(1)))
            .repondre("des chips", soiree, listOf("zxqw" to null, "chips" to null))
        // Comme sans modèle : une question sur les chips.
        assertTrue(r, "chips" in r.lowercase() && r.contains("?"))
    }

    @Test
    fun quantiteManquante_demandeeAvantLeBilan() {
        val a = Assistant(avecBoissons, Redaction(Random(1)))
        val premiere = a.repondre("des lentilles et 200 g de pâtes", soiree, listOf("lentilles" to null, "pâtes" to 200.0))
        if (a.attendUneQuantite) {
            assertTrue(premiere, premiere.contains("?"))
            val bilan = a.repondre("150", soiree)
            assertTrue(bilan, "150 g de lentille" in bilan && "200 g de pâtes" in bilan)
        } else {
            assertTrue(premiere, "lentille" in premiere && "200 g de pâtes" in premiere)
        }
    }

    @Test
    fun cinquanteCl_enMl() {
        val a = Assistant(avecBoissons, Redaction(Random(1)))
        a.repondre("50 cl de coca et un croissant", soiree, listOf("coca" to 50.0, "croissant" to 1.0))
        val r = a.repondre("60", soiree)
        assertTrue(r, r.startsWith("50 cl de"))
    }
}
