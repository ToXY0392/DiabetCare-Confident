package fr.diabetcare.confident.feature.dose

import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valeurs fictives uniquement : aucun réglage réel dans ce dépôt public. */
class CalculateurDoseTest {
    private val parametres = ParametresPdm(
        unite = UniteGlycemie.MG_DL,
        // 00:00–06:00 : 1 U / 12 g ; à partir de 06:00 : 1 U / 8 g.
        ratioIG = listOf(Segment(0, 12.0), Segment(360, 8.0)),
        facteurCorrection = listOf(Segment(0, 50.0), Segment(720, 40.0)),
        glycemieCible = listOf(Segment(0, 120.0)),
        corrigerAuDessusDe = listOf(Segment(0, 150.0)),
        dureeActionInsulineHeures = 3.0,
        bolusMaxU = 10.0,
        source = SourceParametres.MANUEL,
        valideLeEpochMs = 0,
    )

    private fun estimer(glucides: Double, glycemie: Int?, minute: Int = 480, bolusRecent: Boolean = false) =
        CalculateurDose.estimer(parametres, DemandeDose(glucides, glycemie, minute, bolusRecent))

    private fun estimation(glucides: Double, glycemie: Int?, minute: Int = 480, bolusRecent: Boolean = false) =
        estimer(glucides, glycemie, minute, bolusRecent) as ResultatDose.Estimation

    @Test
    fun repasSeul_sousLeSeuil() {
        val r = estimation(60.0, 130)
        // Entre la cible et le seuil : ni correction ni réduction.
        assertEquals(7.5, r.doseRepasU, 1e-9)
        assertEquals(0.0, r.correctionU, 1e-9)
        assertEquals(7.5, r.totalU, 1e-9)
        assertFalse(r.plafonneAuBolusMax)
        assertEquals(SansCorrection.SOUS_LE_SEUIL, r.sansCorrection)
    }

    @Test
    fun seuilExact_pasDeCorrection() {
        assertEquals(SansCorrection.SOUS_LE_SEUIL, estimation(0.0, 150).sansCorrection)
    }

    @Test
    fun repasEtCorrection() {
        // 40 g / 8 = 5 U ; (220 − 120) / 50 = 2 U.
        val r = estimation(40.0, 220)
        assertEquals(5.0, r.doseRepasU, 1e-9)
        assertEquals(2.0, r.correctionU, 1e-9)
        assertEquals(7.0, r.totalU, 1e-9)
        assertNull(r.sansCorrection)
    }

    @Test
    fun segmentsSelonLHeure() {
        // 05:59 : ratio 12 ; 06:00 : ratio 8 ; 12:00 : facteur 40.
        assertEquals(5.0, estimation(60.0, null, minute = 359).doseRepasU, 1e-9)
        assertEquals(7.5, estimation(60.0, null, minute = 360).doseRepasU, 1e-9)
        assertEquals(2.5, estimation(0.0, 220, minute = 720).correctionU, 1e-9)
    }

    @Test
    fun sousLaCible_correctionInverse() {
        // 40 g / 8 = 5 U ; (95 − 120) / 50 = −0,5 U.
        val r = estimation(40.0, 95)
        assertEquals(5.0, r.doseRepasU, 1e-9)
        assertEquals(-0.5, r.correctionU, 1e-9)
        assertEquals(4.5, r.totalU, 1e-9)
        assertNull(r.sansCorrection)
    }

    @Test
    fun correctionInverse_memeApresUnBolusRecent() {
        assertEquals(4.5, estimation(40.0, 95, bolusRecent = true).totalU, 1e-9)
    }

    @Test
    fun correctionInverse_jamaisSousZero() {
        // 2 g / 8 = 0,25 U ; (70 − 120) / 50 = −1 U.
        assertEquals(0.0, estimation(2.0, 70).totalU, 1e-9)
    }

    @Test
    fun glycemieInconnue_repasSeul() {
        val r = estimation(24.0, null)
        assertEquals(3.0, r.totalU, 1e-9)
        assertEquals(SansCorrection.GLYCEMIE_INCONNUE, r.sansCorrection)
    }

    @Test
    fun bolusRecent_pasDeCorrection() {
        val r = estimation(40.0, 250, bolusRecent = true)
        assertEquals(0.0, r.correctionU, 1e-9)
        assertEquals(5.0, r.totalU, 1e-9)
        assertEquals(SansCorrection.BOLUS_RECENT, r.sansCorrection)
    }

    @Test
    fun hypo_aucuneDose() {
        assertEquals(ResultatDose.Hypo(69), estimer(60.0, 69))
        assertTrue(estimer(60.0, CalculateurDose.SEUIL_HYPO_MG_DL) is ResultatDose.Estimation)
    }

    @Test
    fun plafondAuBolusMax() {
        val r = estimation(120.0, 300)
        assertEquals(10.0, r.totalU, 1e-9)
        assertTrue(r.plafonneAuBolusMax)
    }

    @Test
    fun bolusMaxExact_nonPlafonne() {
        val r = estimation(80.0, 130)
        assertEquals(10.0, r.totalU, 1e-9)
        assertFalse(r.plafonneAuBolusMax)
    }

    @Test
    fun arrondiVersLeBasAuPas() {
        // 50 g / 8 = 6,25 U exact ; 51 g / 8 = 6,375 → 6,35.
        assertEquals(6.25, estimation(50.0, null).totalU, 1e-9)
        assertEquals(6.35, estimation(51.0, null).totalU, 1e-9)
        assertEquals(0.3, CalculateurDose.arrondirAuPas(0.3), 1e-9)
        assertEquals(0.0, CalculateurDose.arrondirAuPas(0.049), 1e-9)
    }

    @Test
    fun zeroGlucides_zeroDose() {
        assertEquals(0.0, estimation(0.0, 120).totalU, 1e-9)
    }

    @Test
    fun entreesInvalides_refusees() {
        assertThrows(IllegalArgumentException::class.java) { estimer(-1.0, 100) }
        assertThrows(IllegalArgumentException::class.java) { estimer(10.0, 100, minute = 1440) }
        assertThrows(IllegalArgumentException::class.java) { estimer(10.0, 100, minute = -1) }
        assertThrows(IllegalArgumentException::class.java) {
            CalculateurDose.estimer(parametres.copy(bolusMaxU = 0.0), DemandeDose(10.0, 100, 0, false))
        }
    }

    @Test
    fun messagesEtAvertissement() {
        assertEquals("Le PDM reste l'unique décisionnaire.", CalculateurDose.AVERTISSEMENT)
        SansCorrection.entries.forEach { assertTrue(it.message.isNotBlank()) }
    }
}
