package fr.diabetcare.confident.onboarding

/**
 * Textes du premier lancement, au vouvoiement (le « tu » commence à l'écran du prénom).
 * Ligne commençant par "## " = intertitre. Toute modification : incrémenter VERSION_AVERTISSEMENTS_COURANTE.
 */
data class TexteLegal(val titre: String, val lignes: List<String>)

val TEXTES_LEGAUX = listOf(
    TexteLegal(
        "Avertissement médical",
        listOf(
            "## Ce que l'app n'est pas",
            "DiabetCare Confident n'est pas un dispositif médical. Elle n'a reçu aucun marquage CE médical ni aucune certification, et n'a pas été évaluée par une autorité de santé.",
            "Elle ne pilote pas votre pompe, ne remplace pas votre PDM Omnipod 5 et ne remplace pas votre équipe soignante.",
            "## Ce qu'elle fait",
            "Elle estime les glucides de ce que vous mangez ou buvez, à partir de la table Ciqual et de ce que vous lui dites (poids, photo, quantité).",
            "Avec les réglages que vous avez recopiés depuis votre PDM, elle calcule une dose indicative. Si vos réglages sont justes, ce chiffre devrait être proche de celui de votre PDM, mais il peut différer.",
            "## Les limites",
            "Une estimation de glucides peut se tromper : portion mal évaluée, photo ambiguë, recette différente de la table.",
            "La glycémie vient de votre capteur Dexcom G7. Si le capteur est en préchauffage, déconnecté ou en erreur, l'app peut ne pas avoir la valeur à jour.",
            "L'insuline encore active, le sport, l'alcool, la maladie ou le stress changent votre besoin réel. L'app n'en tient compte qu'en partie.",
            "## Ce qui décide",
            "C'est toujours votre PDM qui calcule et délivre le bolus. C'est vous qui validez, sur votre PDM.",
            "En cas de doute, de malaise, d'hypo ou d'hyper inhabituelle : suivez votre protocole habituel et contactez un professionnel de santé. En urgence, appelez le 15 ou le 112.",
        ),
    ),
    TexteLegal(
        "Vos données",
        listOf(
            "## Ce qui est enregistré",
            "Votre prénom, les lectures de votre capteur, ce que vous dites avoir mangé ou bu, et les réglages de votre PDM que vous saisissez.",
            "Les photos de repas servent à estimer les glucides, puis ne sont pas conservées.",
            "## Où c'est stocké",
            "Uniquement sur ce téléphone, dans une base chiffrée. Personne d'autre n'y a accès, pas même nous.",
            "L'app n'a pas la permission d'accéder à internet : techniquement, elle ne peut rien envoyer. Pas de compte, pas de publicité, pas de statistiques d'usage.",
            "## Combien de temps",
            "Lectures du capteur : 30 jours. Repas : 90 jours, avec seulement le dernier repas de chaque aliment au-delà, pour reconnaître « comme d'hab ».",
            "Ces données servent seulement à la conversation (vous reconnaître, apprendre vos heures de repas). Il n'y a pas de journal à consulter.",
            "## Vos droits",
            "Vous pouvez tout effacer à tout moment depuis les réglages, ou en désinstallant l'app.",
            "Les sauvegardes automatiques d'Android sont désactivées pour cette app : vos données ne partent pas dans le cloud.",
        ),
    ),
    TexteLegal(
        "Conditions d'utilisation",
        listOf(
            "Version de travail, à faire relire par un juriste avant toute diffusion.",
            "## 1. Objet",
            "DiabetCare Confident est un assistant personnel qui aide une personne vivant avec un diabète de type 1 à estimer les glucides de ses repas et à réfléchir à son bolus.",
            "## 2. Usage personnel",
            "L'app est destinée à votre usage personnel. Elle ne doit pas servir à soigner une autre personne ni être utilisée par un professionnel comme outil de prescription.",
            "## 3. Pas de dispositif médical",
            "L'app n'est pas un dispositif médical (voir l'avertissement médical). Ses résultats sont indicatifs.",
            "## 4. Votre responsabilité",
            "Vous utilisez l'app sous votre responsabilité, en complément de votre suivi médical. Vous restez seul juge des doses que vous vous administrez, et vous les validez sur votre PDM.",
            "Vous vous engagez à recopier vos réglages PDM avec soin et à les mettre à jour quand votre équipe soignante les change.",
            "## 5. Sans garantie",
            "L'app est fournie telle quelle, sans garantie d'exactitude, de disponibilité ou d'absence d'erreur. Dans les limites de la loi, l'éditeur n'est pas responsable des conséquences de son utilisation.",
            "## 6. Évolution",
            "Ces conditions peuvent changer. Si c'est le cas, l'app vous les présentera de nouveau et vous demandera de les accepter avant de continuer.",
            "## 7. Droit applicable",
            "Ces conditions sont soumises au droit français.",
        ),
    ),
)
