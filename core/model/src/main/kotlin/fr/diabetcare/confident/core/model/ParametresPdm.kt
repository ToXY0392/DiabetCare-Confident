package fr.diabetcare.confident.core.model

enum class UniteGlycemie { MG_DL, MMOL_L }

enum class SourceParametres { SCAN, MANUEL }

/** Valeur applicable de [debutMinutes] (depuis minuit) jusqu'au début du segment suivant. */
data class Segment(val debutMinutes: Int, val valeur: Double)

/**
 * Réglages Omnipod 5 recopiés par l'utilisateur. Glycémies toujours stockées en mg/dL,
 * [unite] ne sert qu'à l'affichage et à la saisie.
 */
data class ParametresPdm(
    val unite: UniteGlycemie,
    /** Grammes de glucides couverts par 1 U. */
    val ratioIG: List<Segment>,
    /** mg/dL de baisse pour 1 U. */
    val facteurCorrection: List<Segment>,
    /** mg/dL. */
    val glycemieCible: List<Segment>,
    /** mg/dL. */
    val corrigerAuDessusDe: List<Segment>,
    val dureeActionInsulineHeures: Double,
    val bolusMaxU: Double,
    val source: SourceParametres,
    val valideLeEpochMs: Long,
)

const val MG_DL_PAR_MMOL_L = 18.0

/**
 * Bornes de plausibilité : rejettent une erreur de lecture ou de frappe évidente.
 * Elles ne remplacent pas la relecture des valeurs sur le PDM.
 */
object BornesPdm {
    val RATIO_IG = 1.0..150.0
    val FACTEUR_CORRECTION = 1.0..400.0
    val GLYCEMIE_CIBLE = 110.0..150.0
    val CORRIGER_AU_DESSUS_DE = 110.0..200.0
    val DUREE_ACTION_HEURES = 2.0..6.0
    val BOLUS_MAX = 0.05..30.0
}

/** Liste vide = paramètres valides. */
fun ParametresPdm.erreurs(): List<String> = buildList {
    verifierSegments("Ratio I/G", ratioIG, BornesPdm.RATIO_IG)
    verifierSegments("Facteur de correction", facteurCorrection, BornesPdm.FACTEUR_CORRECTION)
    verifierSegments("Glycémie cible", glycemieCible, BornesPdm.GLYCEMIE_CIBLE)
    verifierSegments("Corriger au-dessus de", corrigerAuDessusDe, BornesPdm.CORRIGER_AU_DESSUS_DE)
    for (minute in (glycemieCible + corrigerAuDessusDe).map { it.debutMinutes }.distinct()) {
        val cible = glycemieCible.valeurA(minute)
        val seuil = corrigerAuDessusDe.valeurA(minute)
        if (cible != null && seuil != null && seuil < cible) {
            add("« Corriger au-dessus de » est sous la cible à ${formaterHeure(minute)}")
        }
    }
    if (dureeActionInsulineHeures !in BornesPdm.DUREE_ACTION_HEURES) {
        add("Durée d'action de l'insuline hors bornes (2 à 6 h)")
    }
    if (bolusMaxU !in BornesPdm.BOLUS_MAX) add("Bolus maximum hors bornes (0,05 à 30 U)")
}

private fun MutableList<String>.verifierSegments(
    nom: String,
    segments: List<Segment>,
    bornes: ClosedFloatingPointRange<Double>,
) {
    if (segments.isEmpty()) {
        add("$nom : aucun segment")
        return
    }
    if (segments.first().debutMinutes != 0) add("$nom : le premier segment doit commencer à 00:00")
    if (segments.zipWithNext().any { (a, b) -> b.debutMinutes <= a.debutMinutes }) {
        add("$nom : heures de début non croissantes")
    }
    if (segments.any { it.debutMinutes !in 0 until 24 * 60 }) add("$nom : heure invalide")
    segments.filter { it.valeur !in bornes }.forEach {
        add("$nom à ${formaterHeure(it.debutMinutes)} : ${it.valeur} hors bornes")
    }
}

/** Valeur en vigueur à [minute] (0..1439), ou null sans segment. */
fun List<Segment>.valeurA(minute: Int): Double? = lastOrNull { it.debutMinutes <= minute }?.valeur

fun formaterHeure(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
