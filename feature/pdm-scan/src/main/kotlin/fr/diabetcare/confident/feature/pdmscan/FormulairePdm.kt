package fr.diabetcare.confident.feature.pdmscan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.diabetcare.confident.core.model.MG_DL_PAR_MMOL_L
import fr.diabetcare.confident.core.model.ParametresPdm
import fr.diabetcare.confident.core.model.Segment
import fr.diabetcare.confident.core.model.SourceParametres
import fr.diabetcare.confident.core.model.UniteGlycemie
import fr.diabetcare.confident.core.model.erreurs
import fr.diabetcare.confident.core.model.formaterHeure
import kotlin.math.roundToInt

enum class Champ(val titre: String, val parSegment: Boolean, val glycemie: Boolean, val consigneScan: String) {
    RATIO_IG("Ratio I/G (g pour 1 U)", true, false, "Affichez l'écran « Ratio I/G » du PDM."),
    FACTEUR_CORRECTION("Facteur de correction (pour 1 U)", true, true, "Affichez l'écran « Facteur de correction »."),
    GLYCEMIE_CIBLE("Glycémie cible", true, true, "Affichez l'écran « Glycémie cible »."),
    CORRIGER_AU_DESSUS_DE("Corriger au-dessus de", true, true, "Affichez l'écran « Corriger au-dessus de »."),
    DUREE_ACTION("Durée d'action de l'insuline (h)", false, false, "Affichez l'écran « Durée d'action de l'insuline »."),
    BOLUS_MAX("Bolus maximum (U)", false, false, "Affichez l'écran « Bolus maximum »."),
}

class LigneSegment(heure: String, valeur: String) {
    var heure by mutableStateOf(heure)
    var valeur by mutableStateOf(valeur)
}

/** Brouillon éditable. Rien n'est enregistré avant [versParametres] sans erreur et la validation explicite. */
class FormulairePdm(initial: ParametresPdm?) {
    var unite by mutableStateOf(initial?.unite ?: UniteGlycemie.MG_DL)
        private set
    var scanUtilise by mutableStateOf(false)
    val segments = Champ.entries.filter { it.parSegment }.associateWith { champ ->
        mutableStateListOf<LigneSegment>().apply {
            val existants = initial?.let { segmentsDe(it, champ) }.orEmpty()
            if (existants.isEmpty()) {
                add(LigneSegment("00:00", ""))
            } else {
                existants.forEach { add(LigneSegment(formaterHeure(it.debutMinutes), afficher(champ, it.valeur))) }
            }
        }
    }
    var dureeAction by mutableStateOf(initial?.dureeActionInsulineHeures?.let(::formater).orEmpty())
    var bolusMax by mutableStateOf(initial?.bolusMaxU?.let(::formater) ?: BOLUS_MAX_HABITUEL)

    /** Change l'unité d'affichage en convertissant les glycémies déjà saisies. */
    fun changerUnite(nouvelle: UniteGlycemie) {
        if (nouvelle == unite) return
        for (champ in segments.keys.filter { it.glycemie }) {
            segments.getValue(champ).forEach { ligne ->
                nombre(ligne.valeur)?.let { ligne.valeur = afficherEn(nouvelle, versMgDl(it)) }
            }
        }
        unite = nouvelle
    }

    /** Remplace les valeurs d'un champ par celles lues par l'OCR. False si rien n'a été reconnu. */
    fun appliquerScan(champ: Champ, texte: String): Boolean {
        if (champ.parSegment) {
            val lus = AnalyseurTextePdm.segments(texte)
            if (lus.isEmpty()) return false
            segments.getValue(champ).apply {
                clear()
                lus.forEach { add(LigneSegment(formaterHeure(it.debutMinutes), formater(it.valeur))) }
            }
        } else {
            val valeur = AnalyseurTextePdm.valeurUnique(texte) ?: return false
            if (champ == Champ.DUREE_ACTION) dureeAction = formater(valeur) else bolusMax = formater(valeur)
        }
        scanUtilise = true
        return true
    }

    /** Remplit tous les champs lus sur l'écran « Bolus » (une seule photo). Renvoie les champs reconnus. */
    fun appliquerEcranBolus(texte: String): Set<Champ> {
        val lus = AnalyseurTextePdm.ecranBolus(texte)
        lus.forEach { (champ, valeur) ->
            if (champ.parSegment) {
                segments.getValue(champ).apply { clear(); add(LigneSegment("00:00", formater(valeur))) }
            } else if (champ == Champ.DUREE_ACTION) {
                dureeAction = formater(valeur)
            }
        }
        if (lus.isNotEmpty()) scanUtilise = true
        return lus.keys
    }

    /** Paramètres prêts à enregistrer, ou la liste des erreurs à corriger. */
    fun versParametres(maintenantEpochMs: Long): Result {
        val erreurs = mutableListOf<String>()
        fun lireSegments(champ: Champ): List<Segment> = segments.getValue(champ).mapNotNull { ligne ->
            val debut = AnalyseurTextePdm.minutes(ligne.heure)
            val valeur = nombre(ligne.valeur)
            if (debut == null || valeur == null) {
                erreurs += "${champ.titre} : ligne « ${ligne.heure} » incomplète"
                null
            } else {
                Segment(debut, if (champ.glycemie) versMgDl(valeur).toDouble() else valeur)
            }
        }
        val duree = nombre(dureeAction).also { if (it == null) erreurs += "Durée d'action manquante" }
        val bolus = nombre(bolusMax).also { if (it == null) erreurs += "Bolus maximum manquant" }
        val p = ParametresPdm(
            unite = unite,
            ratioIG = lireSegments(Champ.RATIO_IG),
            facteurCorrection = lireSegments(Champ.FACTEUR_CORRECTION),
            glycemieCible = lireSegments(Champ.GLYCEMIE_CIBLE),
            corrigerAuDessusDe = lireSegments(Champ.CORRIGER_AU_DESSUS_DE),
            dureeActionInsulineHeures = duree ?: 0.0,
            bolusMaxU = bolus ?: 0.0,
            source = if (scanUtilise) SourceParametres.SCAN else SourceParametres.MANUEL,
            valideLeEpochMs = maintenantEpochMs,
        )
        erreurs += p.erreurs()
        return if (erreurs.isEmpty()) Result.Ok(p) else Result.Erreurs(erreurs.distinct())
    }

    sealed interface Result {
        data class Ok(val parametres: ParametresPdm) : Result
        data class Erreurs(val messages: List<String>) : Result
    }

    private fun versMgDl(valeur: Double): Int =
        (if (unite == UniteGlycemie.MMOL_L) valeur * MG_DL_PAR_MMOL_L else valeur).roundToInt()

    private fun afficher(champ: Champ, valeur: Double) =
        if (champ.glycemie) afficherEn(unite, valeur.roundToInt()) else formater(valeur)

    private companion object {
        /** Réglé ainsi par la plupart des soignants ; prérempli, modifiable. */
        const val BOLUS_MAX_HABITUEL = "20"

        fun segmentsDe(p: ParametresPdm, champ: Champ) = when (champ) {
            Champ.RATIO_IG -> p.ratioIG
            Champ.FACTEUR_CORRECTION -> p.facteurCorrection
            Champ.GLYCEMIE_CIBLE -> p.glycemieCible
            Champ.CORRIGER_AU_DESSUS_DE -> p.corrigerAuDessusDe
            else -> emptyList()
        }

        fun afficherEn(unite: UniteGlycemie, mgDl: Int) =
            if (unite == UniteGlycemie.MMOL_L) formater(mgDl / MG_DL_PAR_MMOL_L, decimales = 1) else mgDl.toString()

        fun nombre(texte: String) = texte.trim().replace(',', '.').toDoubleOrNull()

        /** Virgule française, sans « ,0 » inutile. Deux décimales par défaut (bolus au 0,05 U). */
        fun formater(v: Double, decimales: Int = 2): String {
            val facteur = if (decimales == 1) 10.0 else 100.0
            val arrondi = (v * facteur).roundToInt() / facteur
            return if (arrondi % 1.0 == 0.0) arrondi.toInt().toString() else arrondi.toString().replace('.', ',')
        }
    }
}
