package fr.diabetcare.confident.feature.assistant

import java.time.Instant
import java.time.ZoneId

/**
 * Apprend les heures de repas à partir de l'historique : des repas espacés de moins d'une heure
 * forment un créneau ; un créneau compte s'il revient au moins [JOURS_MIN] jours différents.
 * Rien n'est appris tant que l'historique est trop maigre : pas de rappel « au hasard ».
 */
object HeuresRepas {
    const val JOURS_MIN = 3
    const val AVANCE_RAPPEL_MIN = 15
    private const val ECART_MAX_MIN = 60

    /** Minutes du jour (heure habituelle, médiane du créneau), triées. */
    fun apprendre(horodatagesEpochMs: List<Long>, zone: ZoneId): List<Int> {
        val repas = horodatagesEpochMs.map { Instant.ofEpochMilli(it).atZone(zone) }
            .map { (it.hour * 60 + it.minute) to it.toLocalDate() }
            .sortedBy { it.first }
        val creneaux = mutableListOf<MutableList<Pair<Int, java.time.LocalDate>>>()
        for (r in repas) {
            val dernier = creneaux.lastOrNull()
            if (dernier != null && r.first - dernier.last().first <= ECART_MAX_MIN) dernier += r else creneaux += mutableListOf(r)
        }
        return creneaux
            .filter { c -> c.map { it.second }.distinct().size >= JOURS_MIN }
            .map { c -> c.map { it.first }.sorted()[c.size / 2] }
    }

    /** Minute du jour du prochain rappel après [minuteActuelle], ou null si aucune heure apprise. */
    fun prochainRappel(heures: List<Int>, minuteActuelle: Int): Int? {
        val rappels = heures.map { (it - AVANCE_RAPPEL_MIN + 1440) % 1440 }.sorted()
        return rappels.firstOrNull { it > minuteActuelle } ?: rappels.firstOrNull()
    }
}
