package fr.diabetcare.confident.feature.context

import org.junit.Assert.assertEquals
import org.junit.Test

class DetecteurContexteTest {
    private fun d(m: String) = DetecteurContexte.detecter(m)

    @Test
    fun sport() {
        assertEquals(setOf(Evenement.SPORT), d("je vais au foot ce soir"))
        assertEquals(setOf(Evenement.SPORT), d("séance de muscu dans 1 h"))
        assertEquals(setOf(Evenement.SPORT), d("Je pars courir"))
    }

    @Test
    fun soiree() {
        assertEquals(setOf(Evenement.SOIREE), d("je sors ce soir"))
        assertEquals(setOf(Evenement.SOIREE), d("grosse soirée chez des potes"))
    }

    @Test
    fun lesDeux_ouRien() {
        assertEquals(setOf(Evenement.SPORT, Evenement.SOIREE), d("match puis apéro"))
        assertEquals(emptySet<Evenement>(), d("un paquet de chips"))
        assertEquals(emptySet<Evenement>(), d("je fais les courses"))
    }
}
