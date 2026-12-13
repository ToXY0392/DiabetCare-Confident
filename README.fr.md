<div align="center">

# DiabetCare Confident

### Vivre avec son diabète, simplement.

[English](README.md) · **Français**

<img alt="En développement" src="https://img.shields.io/badge/statut-en%20d%C3%A9veloppement-F2B705?style=for-the-badge">
<img alt="100 % local" src="https://img.shields.io/badge/donn%C3%A9es-100%20%25%20locales-34A853?style=for-the-badge">
<img alt="Dexcom G7" src="https://img.shields.io/badge/capteur-Dexcom%20G7-C0CA33?style=for-the-badge">
<img alt="Omnipod 5" src="https://img.shields.io/badge/PDM-Omnipod%205-7CB342?style=for-the-badge">
<img alt="Pas un dispositif médical" src="https://img.shields.io/badge/pas%20un-dispositif%20m%C3%A9dical-EA4335?style=for-the-badge">

</div>

> [!CAUTION]
> **⚕️ Pas un dispositif médical.**
> L'appli est une aide à la réflexion. Elle ne pilote pas la pompe : **votre PDM reste le seul à décider** de toute dose.
> Elle ne remplace ni votre PDM, ni l'avis de votre équipe soignante.

## 🩺 Ce que fait l'appli

DiabetCare Confident est un compagnon Android qui **se parle comme un ami** : vous dites ce que vous mangez, il estime les glucides et vous donne la dose que votre PDM devrait proposer.

> « Je viens de manger un paquet de chips. »
> « Ça pesait combien ? » — « 150 g. »
> « Ça fait environ 77 g de glucides. Ton PDM devrait te proposer autour de 7 U. »

- 💬 **Conversation** courte, amicale et rassurante, jamais alarmiste.
- 🍽️ **Glucides** estimés depuis la table Ciqual, au poids, à la portion ou en photo.
- 📡 **Glycémie** lue en direct sur le **Dexcom G7**, en Bluetooth, jamais saisie à la main.
- 🧮 **Dose** calculée de façon déterministe avec les réglages de votre PDM ; l'IA ne fait que la mise en mots.
- 🎉 **Situations atypiques** : sport, soirée, alcool.

## 🔒 Vos données restent chez vous

- 📍 Tout reste sur le téléphone, dans une base **chiffrée**. L'appli n'a **pas accès à internet**.
- 🚫 Aucun compte, aucun serveur, aucune publicité, aucune mesure d'audience.
- 🗓️ Mémoire bornée : lectures du capteur 30 jours, repas 90 jours. Pas de journal à consulter.
- 🔑 *Prévu, désactivé par défaut :* une IA en ligne avec **votre propre** clé d'API (Gemini, Claude, OpenAI). Seule la phrase tapée serait envoyée, après un consentement dédié ; jamais la glycémie ni les réglages.

## 🚧 Où en est le projet

| Étape | État |
|---|---|
| Onboarding, consentement, stockage chiffré | ✅ |
| Lecture du Dexcom G7 (mode compagnon) | ✅ |
| Réglages PDM (saisie ou photo) | ✅ |
| Calcul de dose déterministe | ✅ |
| Assistant texte (repas, boissons, sport, rappels) | ✅ |
| Interface conversationnelle, mode vocal, « Tout effacer » | ✅ |
| Bibliothèque des boissons et cocktails (620 boissons sourcées) | ✅ |
| IA locale (Gemma 4 E2B) pour comprendre les phrases libres | 🧪 mesurée : 57/60 sur émulateur |
| Plusieurs aliments dans une phrase | ⏳ |
| Option clé d'API personnelle | ⏳ |
| Essai sur un vrai téléphone | ⏳ |

Détail : [PLAN.md](PLAN.md) et le tableau GitHub Projects.

## 📚 Données

Glucides des aliments : Table de composition nutritionnelle **Ciqual 2025**, ANSES (doi:10.57745/RDMHWY), Licence Ouverte Etalab 2.0. Extrait embarqué : `feature/meal/src/main/assets/ciqual_glucides.csv`.
Produits de marque : extrait d'**Open Food Facts** (produits vendus en France avec glucides, scannés au moins 5 fois), © contributeurs Open Food Facts, licence Open Database License (ODbL). Extrait embarqué : `feature/meal/src/main/assets/off_glucides.csv`.

## ⚖️ Licence

Aucune licence : tous droits réservés.

## 🛠️ Développeurs

<details>
<summary><b>Compiler depuis les sources</b></summary>

<br>

Il faut un **JDK 17+** (celui d'Android Studio convient) et le SDK Android `platforms;android-37.1`.

```bash
./gradlew build          # compilation, tests unitaires, lint
./gradlew assembleDebug  # APK debug : app/build/outputs/apk/debug/
```

</details>

<details>
<summary><b>Structure du projet</b></summary>

<br>

| Module | Rôle |
|---|---|
| `app` | Navigation, onboarding |
| `core/model` | Entités (Kotlin pur) |
| `core/data` | Stockage chiffré |
| `core/security` | Keystore, consentement |
| `feature/cgm-bridge` | Lecture Dexcom G7 en Bluetooth (écoute seule) |
| `feature/pdm-scan` | Réglages PDM (saisie ou photo) |
| `feature/meal` | Base aliments Ciqual, quantités, portions |
| `feature/dose` | Calcul déterministe, sans écran (sert l'assistant) |
| `feature/context` | Sport, soirée, alcool |
| `feature/assistant` | Conversation, puis IA locale et voix |
| `feature/charts` | Graphiques à la demande |
| `design/` | Maquette de l'interface |

</details>

<details>
<summary><b>Branches</b></summary>

<br>

- `main` : publication, protégée (PR + CI verte).
- `develop/integration` : intégration ; branches de travail `feat/…`, `fix/…`, `design/…`.

</details>

<br>

<sub>Dexcom et Dexcom G7 sont des marques de Dexcom, Inc. ; Omnipod 5 est une marque d'Insulet Corporation ; Android est une marque de Google LLC. Ce projet indépendant n'est ni affilié à ces sociétés, ni approuvé par elles.</sub>
