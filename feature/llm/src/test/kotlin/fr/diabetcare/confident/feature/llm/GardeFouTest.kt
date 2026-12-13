package fr.diabetcare.confident.feature.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valeurs fictives uniquement. */
class GardeFouTest {
    private val original = "150 g de chips, ça fait environ 77 g de glucides. Ton PDM devrait te proposer autour de 6,4 U."

    @Test
    fun memesChiffres_autreTournure_accepte() {
        assertTrue(GardeFou.accepte(original, "Pour 150 g de chips, compte environ 77 g de glucides : ton PDM proposera autour de 6,4 U."))
    }

    @Test
    fun pointDecimal_equivautVirgule() {
        assertTrue(GardeFou.accepte(original, "150 g de chips : environ 77 g de glucides, et autour de 6.4 U sur ton PDM."))
    }

    @Test
    fun chiffreModifie_refuse() {
        assertFalse(GardeFou.accepte(original, "150 g de chips : environ 77 g de glucides, et autour de 7 U."))
    }

    @Test
    fun chiffreAjoute_refuse() {
        assertFalse(GardeFou.accepte(original, "150 g de chips, 77 g de glucides, 6,4 U. Recontrôle dans 2 heures."))
    }

    @Test
    fun chiffreOublie_refuse() {
        assertFalse(GardeFou.accepte(original, "Ça fait environ 77 g de glucides, autour de 6,4 U."))
    }

    @Test
    fun vide_tropLong_ouAlarmiste_refuse() {
        assertFalse(GardeFou.accepte(original, "  "))
        assertFalse(GardeFou.accepte(original, original + " " + "x".repeat(300)))
        assertFalse(GardeFou.accepte(original, "Attention : 150 g de chips, 77 g de glucides, 6,4 U."))
    }

    @Test
    fun sansChiffre_accepteUneQuestion() {
        assertTrue(GardeFou.accepte("Tu grignotes quoi ?", "Alors, qu'est-ce que tu grignotes ?"))
    }

    @Test
    fun exemplesDeLaConsigne_passentLeGardeFou() {
        EXEMPLES.forEach { (avant, apres) -> assertTrue(apres, GardeFou.accepte(avant, apres)) }
    }

    @Test
    fun nombres_normalises() {
        assertEquals(listOf("150", "6,4", "77"), GardeFou.nombres(original))
    }
}
