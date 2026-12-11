package fr.diabetcare.confident.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valeurs fictives uniquement. */
class ParametresPdmTest {
    private val valides = ParametresPdm(
        unite = UniteGlycemie.MG_DL,
        ratioIG = listOf(Segment(0, 12.0), Segment(360, 8.0)),
        facteurCorrection = listOf(Segment(0, 50.0)),
        glycemieCible = listOf(Segment(0, 120.0)),
        corrigerAuDessusDe = listOf(Segment(0, 150.0)),
        dureeActionInsulineHeures = 3.0,
        bolusMaxU = 10.0,
        source = SourceParametres.MANUEL,
        valideLeEpochMs = 0,
    )

    @Test
    fun parametresValides_aucuneErreur() = assertEquals(emptyList<String>(), valides.erreurs())

    @Test
    fun premierSegmentApresMinuit_rejete() {
        val p = valides.copy(ratioIG = listOf(Segment(60, 12.0)))
        assertTrue(p.erreurs().any { "00:00" in it })
    }

    @Test
    fun segmentsNonCroissants_rejetes() {
        val p = valides.copy(ratioIG = listOf(Segment(0, 12.0), Segment(600, 8.0), Segment(300, 9.0)))
        assertTrue(p.erreurs().any { "croissantes" in it })
    }

    @Test
    fun segmentsVides_rejetes() {
        assertTrue(valides.copy(facteurCorrection = emptyList()).erreurs().any { "aucun segment" in it })
    }

    @Test
    fun valeurHorsBornes_rejetee() {
        assertTrue(valides.copy(ratioIG = listOf(Segment(0, 0.0))).erreurs().isNotEmpty())
        assertTrue(valides.copy(glycemieCible = listOf(Segment(0, 90.0))).erreurs().isNotEmpty())
        assertTrue(valides.copy(dureeActionInsulineHeures = 8.0).erreurs().isNotEmpty())
        assertTrue(valides.copy(bolusMaxU = 0.0).erreurs().isNotEmpty())
    }

    @Test
    fun seuilDeCorrectionSousLaCible_rejete() {
        val p = valides.copy(
            glycemieCible = listOf(Segment(0, 140.0)),
            corrigerAuDessusDe = listOf(Segment(0, 150.0), Segment(720, 130.0)),
        )
        assertTrue(p.erreurs().any { "12:00" in it })
    }

    @Test
    fun valeurA_prendLeSegmentEnVigueur() {
        assertEquals(12.0, valides.ratioIG.valeurA(0)!!, 0.0)
        assertEquals(12.0, valides.ratioIG.valeurA(359)!!, 0.0)
        assertEquals(8.0, valides.ratioIG.valeurA(1439)!!, 0.0)
        assertNull(emptyList<Segment>().valeurA(10))
    }
}
