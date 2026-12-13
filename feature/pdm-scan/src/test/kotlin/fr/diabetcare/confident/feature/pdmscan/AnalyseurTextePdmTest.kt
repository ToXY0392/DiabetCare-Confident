package fr.diabetcare.confident.feature.pdmscan

import fr.diabetcare.confident.core.model.Segment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Textes OCR fictifs : la mise en page réelle de l'Omnipod 5 reste à confirmer sur photo. */
class AnalyseurTextePdmTest {

    /** Mise en page de l'écran « Bolus » de l'Omnipod 5 (valeurs fictives). */
    @Test
    fun ecranBolusEnUnePhoto() {
        val texte = """
            Bolus
            Calculateur de bolus
            Glucose Cible et Corriger si Supérieur à
            Glucose Cible 120 mg/dL
            Corriger si Supérieur à 140 mg/dL
            Glucose minimum pour les calculs
            70 mg/dL
            Rapport Insuline/Glucides
            9 g de glucides
            Facteur de Correction
            40 mg/dL
            Correction Inverse
            Activé
            Durée d'action de l'insuline
            3 h
        """.trimIndent()
        assertEquals(
            mapOf(
                Champ.GLYCEMIE_CIBLE to 120.0,
                Champ.CORRIGER_AU_DESSUS_DE to 140.0,
                Champ.RATIO_IG to 9.0,
                Champ.FACTEUR_CORRECTION to 40.0,
                Champ.DUREE_ACTION to 3.0,
            ),
            AnalyseurTextePdm.ecranBolus(texte),
        )
    }

    @Test
    fun lettreO_luePourZero() {
        val texte = "Glucose Cible 12O mg/dL\nCorriger si Supérieur à 1OO mg/dL"
        assertEquals(
            mapOf(Champ.GLYCEMIE_CIBLE to 120.0, Champ.CORRIGER_AU_DESSUS_DE to 100.0),
            AnalyseurTextePdm.ecranBolus(texte),
        )
    }

    @Test
    fun segmentsSurUneLigne() {
        val texte = """
            Ratio I/G
            00:00 - 06:00   1 U pour 12 g
            06:00 - 11:00   1 U pour 8,5 g
            11:00 - 00:00   1 U pour 10 g
        """.trimIndent()
        assertEquals(
            listOf(Segment(0, 12.0), Segment(360, 8.5), Segment(660, 10.0)),
            AnalyseurTextePdm.segments(texte),
        )
    }

    @Test
    fun segmentsAvecValeurSeule() {
        val texte = """
            Facteur de correction
            Minuit - 06:00  45 mg/dL
            06:00 - minuit  2,5 mmol/L
        """.trimIndent()
        assertEquals(listOf(Segment(0, 45.0), Segment(360, 2.5)), AnalyseurTextePdm.segments(texte))
    }

    @Test
    fun valeurSurLaLigneSuivante() {
        val texte = "12:00 AM - 6:00 AM\n120\n6:00 AM - 12:00 AM\n130"
        assertEquals(listOf(Segment(0, 120.0), Segment(360, 130.0)), AnalyseurTextePdm.segments(texte))
    }

    @Test
    fun texteSansPlage_aucunSegment() {
        assertEquals(emptyList<Segment>(), AnalyseurTextePdm.segments("Paramètres\nBolus"))
    }

    @Test
    fun valeurUnique_ignoreLesHeures() {
        assertEquals(3.5, AnalyseurTextePdm.valeurUnique("09:41\nDurée d'action de l'insuline\n3,5 heures")!!, 0.0)
        assertEquals(10.0, AnalyseurTextePdm.valeurUnique("Bolus maximum 10 U")!!, 0.0)
        assertNull(AnalyseurTextePdm.valeurUnique("Bolus maximum"))
    }

    @Test
    fun conversionDesHeures() {
        assertEquals(0, AnalyseurTextePdm.minutes("minuit"))
        assertEquals(720, AnalyseurTextePdm.minutes("Midi"))
        assertEquals(0, AnalyseurTextePdm.minutes("12:00 am"))
        assertEquals(810, AnalyseurTextePdm.minutes("1:30 pm"))
        assertEquals(390, AnalyseurTextePdm.minutes("6h30"))
        assertEquals(0, AnalyseurTextePdm.minutes("24:00"))
        assertNull(AnalyseurTextePdm.minutes("25:00"))
    }
}
