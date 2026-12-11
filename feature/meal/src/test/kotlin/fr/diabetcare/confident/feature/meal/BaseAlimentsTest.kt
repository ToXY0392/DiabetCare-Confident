package fr.diabetcare.confident.feature.meal

import java.io.File
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaseAlimentsTest {
    /** La vraie table embarquée dans l'APK. */
    private val base = File("src/main/assets/${BaseAliments.FICHIER}").reader().use(BaseAliments::depuisCsv)

    private fun premier(texte: String) = base.rechercher(texte).first()

    @Test
    fun tableComplete() = assertTrue("${base.taille} aliments", base.taille > 3000)

    @Test
    fun paquetDeChips_chipsNature() {
        val a = premier("je viens de m'envoyer un paquet de chips")
        assertEquals("Chips de pommes de terre nature ou aromatisées", a.nom)
        assertEquals(51.0, a.glucidesPour100g, 0.0)
    }

    @Test
    fun coca_colaSucre() = assertEquals("Cola, sucré", premier("un coca").nom)

    @Test
    fun cocaZero_sansSucre() = assertEquals("Cola, sans sucres ajoutés, avec édulcorants", premier("un coca zéro").nom)

    @Test
    fun pluriel_trouve() = assertTrue(premier("deux bières").nom.startsWith("Bière"))

    @Test
    fun croissant_alimentMoyen() = assertEquals("Croissant, sans précision (aliment moyen)", premier("un croissant").nom)

    @Test
    fun inconnu_vide() {
        assertEquals(emptyList<Aliment>(), base.rechercher("zorglub"))
        assertEquals(emptyList<Aliment>(), base.rechercher("je viens de manger un paquet"))
    }

    @Test
    fun glucides_selonLePoids() = assertEquals(76.5, premier("paquet de chips").glucides(150.0), 1e-9)

    @Test
    fun csv_lu() {
        val b = BaseAliments.depuisCsv(StringReader("code;nom;glucides_100g\n1;Pomme;12.5\n\n"))
        assertEquals(1, b.taille)
        assertEquals(12.5, b.rechercher("pommes").first().glucidesPour100g, 0.0)
    }

    @Test
    fun quantites() {
        assertEquals(150.0, Quantites.grammes("un paquet de 150 g")!!, 0.0)
        assertEquals(150.0, Quantites.grammes("150g")!!, 0.0)
        assertEquals(330.0, Quantites.grammes("33 cl")!!, 0.0)
        assertEquals(1500.0, Quantites.grammes("1,5 l")!!, 0.0)
        assertEquals(45.0, Quantites.grammes(" 45 ")!!, 0.0)
        assertNull(Quantites.grammes("un paquet"))
    }

    @Test
    fun portions() {
        val chips = premier("chips")
        assertEquals(Portion("un petit paquet", 45.0), Portions.suggerer(chips, "un paquet de chips"))
        assertEquals(150.0, Portions.suggerer(chips, "un grand paquet de chips")!!.grammes, 0.0)
        assertEquals(330.0, Portions.suggerer(premier("coca"), "un coca")!!.grammes, 0.0)
        assertEquals(250.0, Portions.suggerer(premier("coca"), "un verre de coca")!!.grammes, 0.0)
        assertNull(Portions.suggerer(premier("croissant"), "un croissant"))
    }
}
