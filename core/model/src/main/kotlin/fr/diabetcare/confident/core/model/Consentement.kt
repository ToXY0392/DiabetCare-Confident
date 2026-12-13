package fr.diabetcare.confident.core.model

/** Acceptation des avertissements par l'utilisateur. */
data class Consentement(
    val versionAvertissements: Int,
    val accepteLeEpochMs: Long,
)

/** Incrémenter à chaque changement du texte des avertissements : force un nouveau consentement. */
const val VERSION_AVERTISSEMENTS_COURANTE = 2 // 2 : avertissement médical, données, CGU (premier lancement de la maquette)
