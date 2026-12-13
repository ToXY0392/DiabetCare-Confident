package fr.diabetcare.confident.feature.context

/** Épisode en cours, pour ne prévenir qu'une fois. */
enum class EtatAlerte { AUCUN, BAS, HAUT }

enum class Alerte { BAISSE_RAPIDE, HAUSSE_FORTE }

/**
 * Alertes G7 seulement quand il y a quelque chose à faire : une baisse lente entre deux repas est normale et ne
 * déclenche rien. Une alerte par épisode, réarmée quand la glycémie revient entre 90 et 250 mg/dL.
 * Sous 70 mg/dL, l'app Dexcom sonne déjà : on ne double pas.
 */
object AlertesGlycemie {
    const val SEUIL_BAS_MG_DL = 90
    const val SEUIL_HAUT_MG_DL = 250
    private const val HYPO_DEXCOM_MG_DL = 70

    /** Flèches G7 les plus fortes (≥ 2 mg/dL/min), jamais les obliques. */
    private const val CHUTE = "DOWN"
    private const val MONTEE = "UP"

    fun evaluer(valeurMgDl: Int, tendance: String, etat: EtatAlerte): Pair<Alerte?, EtatAlerte> = when {
        valeurMgDl in (SEUIL_BAS_MG_DL + 1) until SEUIL_HAUT_MG_DL -> null to EtatAlerte.AUCUN
        valeurMgDl < HYPO_DEXCOM_MG_DL -> null to EtatAlerte.BAS
        etat != EtatAlerte.BAS && valeurMgDl <= SEUIL_BAS_MG_DL && tendance == CHUTE -> Alerte.BAISSE_RAPIDE to EtatAlerte.BAS
        etat != EtatAlerte.HAUT && valeurMgDl >= SEUIL_HAUT_MG_DL && tendance == MONTEE -> Alerte.HAUSSE_FORTE to EtatAlerte.HAUT
        else -> null to etat
    }

    /** Ce que je vois, ce que tu peux faire : une phrase, sans alarmisme. */
    fun message(alerte: Alerte, valeurMgDl: Int) = when (alerte) {
        Alerte.BAISSE_RAPIDE -> "Ça baisse vite ($valeurMgDl ↓). Un petit sucre maintenant, et c'est réglé."
        Alerte.HAUSSE_FORTE -> "Ça monte franchement ($valeurMgDl ↑). Un œil sur ton PDM ?"
    }
}
