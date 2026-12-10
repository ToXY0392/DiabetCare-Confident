# DiabetCare Confident — Plan de base

## 1. Stack proposée

| Brique | Choix | Raison |
|---|---|---|
| Plateforme | Android natif, Kotlin, Jetpack Compose | Réutilise la logique BLE Kotlin de Glucose For Watch ; mode compagnon G7 = Android |
| Architecture | Multi-modules Gradle, MVVM + UDF, Hilt | Isoler le bridge BLE et le calcul de dose |
| Stockage | Room + SQLCipher, clé dans Android Keystore | Chiffré, 100 % local |
| LLM local | Gemma (MediaPipe LLM Inference / AI Edge) | Conversation, ton, structure des notifs |
| OCR PDM | ML Kit Text Recognition (on-device) | Scan paramètres |
| Vision repas | TFLite (classif. aliments) + saisie poids | Estimation glucides |
| Voix | SpeechRecognizer offline + TextToSpeech | Interaction vocale locale |
| Graphiques | Vico (Compose) | Masqués par défaut |

## 2. Modules

```
app/                 navigation, onboarding, DI
core/model           entités (Lecture, Repas, Contexte, ParamètresPDM)
core/data            Room+SQLCipher, repositories
core/security        Keystore, consentement, effacement
feature/cgm-bridge   BLE G7 (copie isolée de GfW, écoute seule)
feature/pdm-scan     caméra + OCR + écran de validation
feature/meal         photo, base aliments, favoris, boissons
feature/dose         calcul DÉTERMINISTE + garde-fou PDM
feature/context      sport, soirée, alcool, risque hypo retardée
feature/assistant    LLM local, chat texte/voix, notifs 3 temps
feature/charts       graphes à la demande
```

## 3. Règles de sécurité non négociables

- **Dose = formule, jamais le LLM.** `glucides/ICR + (glycémie − cible)/ISF`. Le LLM ne fait que reformuler. Chaque affichage : « Le PDM reste l'unique décisionnaire ».
- Insuline active (IOB) inconnue (pas de lien PDM) → l'estimation l'affiche comme limite, ou demande la dernière dose saisie.
- Toute valeur extraite (OCR, photo) → validation explicite avant usage.
- Notifications : gabarit figé `observation → conseil → réassurance`, LLM limité au remplissage.
- Aucune permission INTERNET hors option explicite (voir point ouvert 1).

## 4. Phases

| # | Livrable | Critère de fin |
|---|---|---|
| 0 | Squelette Gradle, modules vides, CI build + tests | `./gradlew build` vert |
| 1 | Onboarding : consentement, avertissements, stockage chiffré | Données illisibles hors app ; tests DAO |
| 2 | Bridge G7 porté depuis GfW | Lectures reçues et stockées en mode compagnon |
| 3 | Scan PDM + validation + saisie manuelle de secours | Paramètres validés persistés |
| 4 | Calculateur dose déterministe + tests unitaires exhaustifs | 100 % couverture `feature/dose` |
| 5 | Repas : base aliments locale, favoris, boissons, puis photo | Flux photo → validation → glucides |
| 6 | Contexte (sport/alcool) + règles hypo retardée | Notifs 3 temps générées |
| 7 | Assistant LLM local texte puis voix | Persona respectée, garde-fou toujours présent |
| 8 | Graphes à la demande, polish UI apaisante | Revue UX |

## 5. Points ouverts (à trancher)

1. **Open Food Facts vs 100 % local** : embarquer un extrait offline (taille APK) ou requête réseau opt-in anonyme ?
2. **Code BLE Glucose For Watch** : dépôt `C:\Dev\Glucose-For-Watch` absent de ce PC → cloner depuis `ToXY0392/Glucose-For-Watch` (privé) pour la phase 2.
3. **iOS** : hors périmètre ? (le mode compagnon G7 est spécifique Android.)
4. **Taille modèle LLM** (~1–2 Go) : téléchargement au premier lancement ou intégré ?
5. **Statut réglementaire** : une estimation de dose peut faire qualifier l'app de dispositif médical (MDR classe IIa+). Usage personnel uniquement ?
