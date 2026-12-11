package fr.diabetcare.confident.feature.context

import java.text.Normalizer

/** Ce que l'utilisateur annonce en passant, sans formulaire : « je vais au foot », « je sors ce soir ». */
enum class Evenement { SPORT, SOIREE }

object DetecteurContexte {
    private val SPORT = Regex(
        """\b(sport|foot|football|basket|hand|rugby|tennis|padel|course|courir|running|footing|jogging|""" +
            """salle|muscu|musculation|velo|natation|nage|piscine|rando|randonnee|crossfit|fitness|danse|match|entrainement|seance)\b""",
    )
    private val SOIREE = Regex("""\b(soiree|sors|sortir|sortie|fete|teuf|bar|boite|apero|anniv|anniversaire)\b""")

    fun detecter(message: String): Set<Evenement> {
        val t = normaliser(message)
        return buildSet {
            if (SPORT.containsMatchIn(t)) add(Evenement.SPORT)
            if (SOIREE.containsMatchIn(t)) add(Evenement.SOIREE)
        }
    }

    private fun normaliser(s: String) =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ")
}
