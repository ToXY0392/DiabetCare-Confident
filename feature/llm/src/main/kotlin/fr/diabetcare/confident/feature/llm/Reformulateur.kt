package fr.diabetcare.confident.feature.llm

/** Met une réponse de l'assistant dans un ton naturel. null = garder la réponse d'origine. */
fun interface Reformulateur {
    suspend fun reformuler(texte: String): String?

    companion object {
        /** Sans modèle : on garde toujours la réponse d'origine. */
        val AUCUN = Reformulateur { null }
    }
}

/**
 * Exemples « réponse de l'assistant → reformulation attendue », tirés des phrases réelles de Redaction.
 * Un petit modèle suit bien mieux des exemples que des règles. Chacun doit passer le [GardeFou].
 */
internal val EXEMPLES = listOf(
    "Ok, coca ! Tu en as bu combien ? Une canette, c'est souvent 33 cl." to
        "Coca, noté ! Tu en as bu combien ? Une canette, c'est souvent 33 cl.",
    "29 cl de vodka red bull, ça fait environ 27 g de glucides. Avec tes réglages, compte autour de 2,45 U, à confirmer sur ton PDM." to
        "Pour 29 cl de vodka red bull, on est autour de 27 g de glucides. Avec tes réglages, ça donne environ 2,45 U, à confirmer sur ton PDM.",
    "200 g de pâtes, ça fait environ 50 g de glucides. Avec tes réglages, ça ferait environ 4,5 U pour ce repas. Ton PDM a le dernier mot." to
        "Tes 200 g de pâtes font environ 50 g de glucides. Avec tes réglages, ce serait autour de 4,5 U pour ce repas. C'est ton PDM qui décide.",
    "Ok, croissant ! La dernière fois c'était 60 g, pareil ? Sinon dis-moi la quantité." to
        "Un croissant ! La dernière fois c'était 60 g, on part pareil ? Sinon, dis-moi la quantité.",
    "Hmm, celui-là je ne le connais pas. Essaie avec un autre mot, genre « croissant » ou « bière » ?" to
        "Celui-là, je ne le connais pas encore. Tu peux essayer un autre mot, comme « croissant » ou « bière » ?",
    "20 g de chips, ça fait environ 10 g de glucides. C'est très peu. 👍" to
        "20 g de chips, ça fait environ 10 g de glucides : c'est très peu. 👍",
)

/** Consigne système de Gemma : ton seulement, jamais de chiffre inventé ni de conseil en plus. */
internal val CONSIGNE = """Tu reformules la réponse d'un assistant pour une personne diabétique de type 1.
Règles :
- Tutoie, ton amical, rassurant, clair. Deux ou trois phrases courtes au plus.
- Garde exactement le même sens et exactement les mêmes nombres, écrits pareil. N'ajoute aucun nombre.
- Garde les mots de l'app : « glucides », « U », « PDM », « réglages ». Ne change pas l'aliment ni la boisson.
- N'ajoute aucun conseil médical, aucune dose, aucune mise en garde. Aucun mot alarmiste.
- Si c'est une question, reste une question.
- Réponds uniquement par la phrase reformulée, sans guillemets ni commentaire.

Exemples (leurs nombres ne servent qu'à l'exemple, reprends toujours ceux de la réponse à reformuler) :
""" + EXEMPLES.joinToString("\n\n") { (avant, apres) -> "Réponse : $avant\nReformulation : $apres" }
