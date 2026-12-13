package fr.diabetcare.confident.feature.meal

import java.io.File
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BaseAlimentsTest {
    /** Les vraies tables embarquées dans l'APK : Ciqual + marques. */
    private val base = BaseAliments(
        listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_MARQUES).flatMap { File("src/main/assets/$it").reader().use(BaseAliments::lireCsv) },
    )

    private fun premier(texte: String) = base.rechercher(texte).first()

    @Test
    fun tableComplete() = assertTrue("${base.taille} aliments", base.taille > 70_000)

    @Test
    fun kinderBueno_marque() {
        val a = premier("j'ai mangé un kinder bueno")
        assertTrue(a.nom, a.nom.startsWith("Kinder Bueno"))
        assertTrue(a.deMarque)
    }

    @Test
    fun redbull_boissonDeMarque() {
        val a = premier("un redbull")
        assertTrue(a.nom, "Red Bull" in a.nom)
        assertTrue(Boissons.estBoisson(a))
    }

    @Test
    fun pomme_resteGeneriqueCiqual() = assertTrue(!premier("une pomme").deMarque)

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
    fun feculents_cuitsParDefaut() {
        for (dit in listOf("des pâtes", "du riz", "de la semoule", "des lentilles")) {
            val nom = premier(dit).nom
            assertTrue("$dit : $nom", "cuit" in nom)
        }
        assertTrue("crues" in premier("des pâtes crues").nom)
    }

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

    @Test
    fun alcools_aliasVersCiqual() {
        assertEquals(1012, premier("j'ai bu deux mojitos").code)
        assertEquals(1013, premier("un whisky coca").code)
        assertEquals(1007, premier("un spritz").code)
        assertEquals(5001, premier("une pinte de bière").code)
        assertEquals(5214, premier("un verre de vin rouge").code)
        assertEquals(5030, premier("une bière sans alcool").code)
        assertEquals("pas d'alias : recherche normale", 4004, premier("des chips").code)
    }

    @Test
    fun alcools_secOuSucre() {
        assertTrue(Boissons.estAlcool(premier("vodka")))
        assertTrue("vodka : pas de sucre", !Boissons.estSucree(premier("vodka")))
        assertTrue("mojito : sucré", Boissons.estSucree(premier("mojito")))
        assertTrue("sans alcool exclu", !Boissons.estAlcool(premier("bière sans alcool")))
        assertTrue(!Boissons.estAlcool(premier("coca")))
    }

    @Test
    fun alcools_portionsDeBar() {
        assertEquals(500.0, Portions.suggerer(premier("pinte"), "une pinte")!!.grammes, 0.0)
        assertEquals(250.0, Portions.suggerer(premier("bière"), "une bière")!!.grammes, 0.0)
        assertEquals(100.0, Portions.suggerer(premier("vin rouge"), "un vin rouge")!!.grammes, 0.0)
        assertEquals(200.0, Portions.suggerer(premier("mojito"), "un mojito")!!.grammes, 0.0)
        assertEquals(40.0, Portions.suggerer(premier("vodka"), "une vodka")!!.grammes, 0.0)
    }

    /** Tables de l'APK avec la liste des boissons sourcées. */
    private val avecBoissons = BaseAliments(
        listOf(BaseAliments.FICHIER, BaseAliments.FICHIER_MARQUES, BaseAliments.FICHIER_BOISSONS)
            .flatMap { File("src/main/assets/$it").reader().use(BaseAliments::lireCsv) },
    )

    private fun boisson(texte: String) = avecBoissons.rechercher(texte).first()

    @Test
    fun boissons_variantes() {
        assertEquals("Vodka Red Bull", boisson("j'ai bu un vodka redbull").nom)
        assertEquals("Whisky Coca", boisson("un sky coca").nom)
        assertEquals("Jägerbomb", boisson("deux jagerbombs").nom)
        assertEquals("la plus longue d'abord", "Vodka Red Bull", boisson("une vodka red bull").nom)
        assertEquals("nom exact d'une boisson", "Desperados", boisson("je bois une desperados").nom)
        assertEquals("nom exact d'une boisson", "Shandy", boisson("un shandy").nom)
    }

    @Test
    fun boissons_motsCourantsPasPrisPourUneBoisson() {
        assertTrue(!Boissons.estBoisson(boisson("un blanc de poulet")))
        assertTrue(!Boissons.estBoisson(boisson("une mousse au chocolat")))
    }

    @Test
    fun boissons_alcoolDapresLesIngredients() {
        assertTrue(Boissons.estAlcool(boisson("un mojito")))
        assertTrue("virgin mojito sans alcool", !Boissons.estAlcool(boisson("un virgin mojito")))
        assertTrue(!Boissons.estAlcool(boisson("un diabolo")))
    }

    @Test
    fun boissons_portionDeLaRecette() {
        val jb = boisson("un jagerbomb")
        assertEquals(240.0, Portions.suggerer(jb, "un jagerbomb")!!.grammes, 0.0)
        assertEquals(500.0, Portions.suggerer(boisson("heineken"), "une pinte de heineken")!!.grammes, 0.0)
        // Jägermeister 4 cl (14,2 g/100) + Red Bull 20 cl (11 g/100) = 27,7 g
        assertEquals(27.7, jb.glucides(240.0), 0.1)
    }
}
