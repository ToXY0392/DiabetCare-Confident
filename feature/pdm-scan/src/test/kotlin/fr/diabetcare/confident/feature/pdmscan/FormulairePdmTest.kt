package fr.diabetcare.confident.feature.pdmscan

import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valeurs fictives uniquement. */
class FormulairePdmTest {
    private fun remplir(f: FormulairePdm) {
        f.segments.getValue(Champ.RATIO_IG)[0].valeur = "12"
        f.segments.getValue(Champ.FACTEUR_CORRECTION)[0].valeur = "2,5"
        f.segments.getValue(Champ.GLYCEMIE_CIBLE)[0].valeur = "6,7"
        f.segments.getValue(Champ.CORRIGER_AU_DESSUS_DE)[0].valeur = "8,3"
        f.dureeAction = "3"
        f.bolusMax = "10"
    }

    @Test
    fun saisieManuelleEnMmol_convertieEnMgDl() {
        val f = FormulairePdm(null)
        f.changerUnite(UniteGlycemie.MMOL_L)
        remplir(f)
        val p = (f.versParametres(1000) as FormulairePdm.Result.Ok).parametres
        assertEquals(listOf(Segment(0, 45.0)), p.facteurCorrection)
        assertEquals(listOf(Segment(0, 121.0)), p.glycemieCible)
        assertEquals(listOf(Segment(0, 149.0)), p.corrigerAuDessusDe)
        assertEquals(SourceParametres.MANUEL, p.source)
        assertEquals(UniteGlycemie.MMOL_L, p.unite)
    }

    @Test
    fun changementDUnite_convertitLesValeursSaisies() {
        val f = FormulairePdm(null)
        f.segments.getValue(Champ.GLYCEMIE_CIBLE)[0].valeur = "120"
        f.changerUnite(UniteGlycemie.MMOL_L)
        assertEquals("6,7", f.segments.getValue(Champ.GLYCEMIE_CIBLE)[0].valeur)
    }

    @Test
    fun champVide_refuse() {
        val f = FormulairePdm(null)
        val r = f.versParametres(1000)
        assertTrue(r is FormulairePdm.Result.Erreurs)
    }

    @Test
    fun scan_remplitLesSegmentsEtMarqueLaSource() {
        val f = FormulairePdm(null)
        f.changerUnite(UniteGlycemie.MMOL_L)
        remplir(f)
        assertTrue(f.appliquerScan(Champ.RATIO_IG, "00:00 - 06:00 1 U pour 12 g\n06:00 - 00:00 1 U pour 9 g"))
        assertEquals(2, f.segments.getValue(Champ.RATIO_IG).size)
        val p = (f.versParametres(1000) as FormulairePdm.Result.Ok).parametres
        assertEquals(listOf(Segment(0, 12.0), Segment(360, 9.0)), p.ratioIG)
        assertEquals(SourceParametres.SCAN, p.source)
    }

    @Test
    fun scanIlisible_neModifieRien() {
        val f = FormulairePdm(null)
        assertFalse(f.appliquerScan(Champ.BOLUS_MAX, "Bolus maximum"))
        assertEquals("20", f.bolusMax)
    }

    @Test
    fun parametresExistants_preRemplis() {
        val f = FormulairePdm(null)
        f.changerUnite(UniteGlycemie.MMOL_L)
        remplir(f)
        val p = (f.versParametres(1000) as FormulairePdm.Result.Ok).parametres
        val g = FormulairePdm(p)
        assertEquals(UniteGlycemie.MMOL_L, g.unite)
        assertEquals("12", g.segments.getValue(Champ.RATIO_IG)[0].valeur)
        assertEquals("3", g.dureeAction)
    }
}
