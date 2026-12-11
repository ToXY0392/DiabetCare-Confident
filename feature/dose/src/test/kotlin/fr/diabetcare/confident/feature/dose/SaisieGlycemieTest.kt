package fr.diabetcare.confident.feature.dose

import fr.diabetcare.confident.feature.dose.SaisieGlycemie.Resultat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaisieGlycemieTest {
    @Test
    fun mgDlPlausible_accepte() {
        assertEquals(Resultat.Ok(180), SaisieGlycemie.verifier(180.0, mmol = false))
        assertEquals(Resultat.Ok(20), SaisieGlycemie.verifier(20.0, mmol = false))
        assertEquals(Resultat.Ok(600), SaisieGlycemie.verifier(600.0, mmol = false))
    }

    @Test
    fun mmolPlausible_convertie() {
        assertEquals(Resultat.Ok(180), SaisieGlycemie.verifier(10.0, mmol = true))
    }

    @Test
    fun saisieEnGParL_detectee() {
        val r = SaisieGlycemie.verifier(1.8, mmol = false) as Resultat.Refus
        assertTrue(r.message, "1,8 g/L = 180 mg/dL" in r.message)
        val r2 = SaisieGlycemie.verifier(0.6, mmol = false) as Resultat.Refus
        assertTrue(r2.message, "0,6 g/L = 60 mg/dL" in r2.message)
        val r3 = SaisieGlycemie.verifier(2.0, mmol = false) as Resultat.Refus
        assertTrue(r3.message, "2 g/L = 200 mg/dL" in r3.message)
    }

    @Test
    fun horsPlage_refusee() {
        assertTrue(SaisieGlycemie.verifier(601.0, mmol = false) is Resultat.Refus)
        assertTrue(SaisieGlycemie.verifier(10.0, mmol = false) is Resultat.Refus)
        assertTrue(SaisieGlycemie.verifier(0.0, mmol = false) is Resultat.Refus)
        assertTrue(SaisieGlycemie.verifier(0.5, mmol = true) is Resultat.Refus)
        assertTrue(SaisieGlycemie.verifier(40.0, mmol = true) is Resultat.Refus)
    }
}
