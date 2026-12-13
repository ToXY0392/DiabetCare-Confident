package fr.diabetcare.confident.feature.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lecture de sorties réelles du banc de compréhension. */
class ComprehensionTest {
    @Test
    fun lignes_nomEtNombre() {
        assertEquals(
            listOf(Element("pizza", 2.0), Element("coca", 1.0)),
            lireElements("pizza ; 2\ncoca ; 1"),
        )
    }

    @Test
    fun sansNombre_nombreNull() {
        assertEquals(listOf(Element("chips", null)), lireElements("chips ;"))
    }

    @Test
    fun virguleDecimale_puces_etTexteEnTrop() {
        assertEquals(
            listOf(Element("riz", 150.5), Element("poulet", null)),
            lireElements("Voici :\n- riz ; 150,5\n* poulet ; poignée"),
        )
    }

    @Test
    fun rienDeValable_null() {
        assertNull(lireElements("Je ne sais pas."))
        assertNull(lireElements(" ; 2"))
    }
}
