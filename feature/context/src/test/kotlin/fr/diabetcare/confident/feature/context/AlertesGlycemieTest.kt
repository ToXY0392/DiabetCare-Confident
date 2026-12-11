package fr.diabetcare.confident.feature.context

import fr.diabetcare.confident.feature.context.Alerte.BAISSE_RAPIDE
import fr.diabetcare.confident.feature.context.Alerte.HAUSSE_FORTE
import fr.diabetcare.confident.feature.context.EtatAlerte.AUCUN
import fr.diabetcare.confident.feature.context.EtatAlerte.BAS
import fr.diabetcare.confident.feature.context.EtatAlerte.HAUT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Valeurs fictives. */
class AlertesGlycemieTest {
    private fun e(v: Int, t: String, etat: EtatAlerte = AUCUN) = AlertesGlycemie.evaluer(v, t, etat)

    @Test
    fun baisseLente_rien() {
        assertEquals(null to AUCUN, e(85, "DOWN_RIGHT"))
        assertEquals(null to AUCUN, e(120, "DOWN"))
    }

    @Test
    fun baisseRapideProcheDuBas_uneAlerte() {
        assertEquals(BAISSE_RAPIDE to BAS, e(88, "DOWN"))
        assertEquals("même épisode : pas de 2e alerte", null to BAS, e(80, "DOWN", BAS))
    }

    @Test
    fun sous70_dexcomSonneDeja() = assertEquals(null to BAS, e(65, "DOWN"))

    @Test
    fun hausseForte_uneAlerte() {
        assertEquals(HAUSSE_FORTE to HAUT, e(260, "UP"))
        assertEquals(null to HAUT, e(280, "UP", HAUT))
        assertEquals("oblique : rien", null to AUCUN, e(260, "UP_RIGHT"))
    }

    @Test
    fun retourDansLaZone_rearme() {
        assertEquals(null to AUCUN, e(140, "FLAT", BAS))
        assertEquals(BAISSE_RAPIDE to BAS, e(90, "DOWN", AUCUN))
    }

    @Test
    fun messages_courtsEtCalmes() {
        Alerte.entries.forEach { a ->
            val m = AlertesGlycemie.message(a, 88).lowercase()
            assertFalse(m, "attention" in m || "danger" in m || "doucement" in m)
        }
    }
}
