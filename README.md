# DiabetCare Confident

Compagnon de santé Android pour le quotidien avec le diabète : conversation bienveillante,
calcul de glucides, anticipation des situations atypiques (sport, soirée, alcool).
**100 % local** : inférence et données restent sur le téléphone, chiffrées.

> ⚠️ **Avertissement médical**
> Ce n'est **pas un dispositif médical**. L'appli est une aide à la réflexion.
> Elle ne pilote pas la pompe : **le PDM reste l'unique décisionnaire** pour toute dose.
> Elle ne remplace ni le PDM ni l'avis de ton équipe soignante.

## État

Phases 0 à 4 faites, phase 5 (assistant texte) en cours. Voir [PLAN.md](PLAN.md) et le tableau GitHub Projects.

## Compiler

Prérequis : JDK 17+ (celui d'Android Studio convient), SDK Android `platforms;android-37.1`.

```bash
./gradlew build          # compilation, tests unitaires, lint
./gradlew assembleDebug  # APK debug : app/build/outputs/apk/debug/
```

## Modules

| Module | Rôle |
|---|---|
| `app` | Navigation, onboarding |
| `core/model` | Entités (Kotlin pur) |
| `core/data` | Stockage chiffré |
| `core/security` | Keystore, consentement |
| `feature/cgm-bridge` | Lecture Dexcom G7 en Bluetooth (écoute seule) |
| `feature/pdm-scan` | Réglages PDM (saisie ou photo) pour configurer les conseils |
| `feature/meal` | Base aliments Ciqual, quantités, portions |
| `feature/dose` | Calcul déterministe, sans écran (sert l'assistant) |
| `feature/context` | Sport, soirée, alcool |
| `feature/assistant` | Conversation amicale et rassurante, puis IA locale et voix |
| `feature/charts` | Graphiques à la demande |

## Branches

- `main` : publication, protégée (PR + CI verte).
- `develop/integration` : intégration ; branches de travail `feat/…`, `fix/…`.

## Données

Glucides des aliments : Table de composition nutritionnelle Ciqual 2025, ANSES (doi:10.57745/RDMHWY),
Licence Ouverte Etalab 2.0. Extrait embarqué : `feature/meal/src/main/assets/ciqual_glucides.csv`.

## Licence

Aucune licence : tous droits réservés.
