package fr.diabetcare.confident.feature.assistant

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Horaires fictifs. */
class HeuresRepasTest {
    private val zone = ZoneOffset.UTC
    private fun t(jour: Int, h: Int, m: Int) =
        LocalDateTime.of(2026, 1, jour, h, m).toInstant(zone).toEpochMilli()

    @Test
    fun troisJours_creneauAppris() {
        val h = listOf(t(1, 12, 10), t(2, 12, 40), t(3, 12, 25), t(1, 19, 50), t(2, 20, 5))
        // Midi : 3 jours → appris (médiane 12:25) ; soir : 2 jours seulement → pas encore.
        assertEquals(listOf(12 * 60 + 25), HeuresRepas.apprendre(h, zone))
    }

    @Test
    fun memeJourPlusieursFois_neCompteQuUneFois() {
        val h = listOf(t(1, 12, 0), t(1, 12, 30), t(1, 12, 50))
        assertEquals(emptyList<Int>(), HeuresRepas.apprendre(h, zone))
    }

    @Test
    fun historiqueVide_rienAppris() {
        assertEquals(emptyList<Int>(), HeuresRepas.apprendre(emptyList(), zone))
        assertNull(HeuresRepas.prochainRappel(emptyList(), 600))
    }

    @Test
    fun prochainRappel_15minAvant_etLendemain() {
        val heures = listOf(12 * 60 + 30, 20 * 60)
        assertEquals(12 * 60 + 15, HeuresRepas.prochainRappel(heures, 9 * 60))
        assertEquals(19 * 60 + 45, HeuresRepas.prochainRappel(heures, 13 * 60))
        assertEquals("après le dernier : premier du lendemain", 12 * 60 + 15, HeuresRepas.prochainRappel(heures, 21 * 60))
    }
}
