# DiabetCare Confident — Plan de base

## 0. Vision

Un **compagnon qui conseille, en conversation**. Le téléphone **n'est pas un PDM** : il n'en imite pas les écrans
et ne « valide » rien. L'utilisateur garde et utilise son PDM (Omnipod 5), qui reste l'unique décisionnaire.

Scénario type : en soirée, « je viens de m'envoyer un paquet de chips ». L'assistant demande le poids, calcule les
glucides et répond en quelques phrases : « 150 g de chips, environ 77 g de glucides. Avec tes réglages, compte autour
de 6,4 U, à confirmer sur ton PDM. Ça peut paraître beaucoup, c'est normal pour cette quantité. »

Ton : **amical, rassurant, clair, court** (2–3 phrases), tutoiement, jamais formel ni alarmiste. Rassurer quand le
bolus paraît gros.

## 1. Stack

| Brique | Choix | Raison |
|---|---|---|
| Plateforme | Android natif, Kotlin, Jetpack Compose | Réutilise la logique BLE Kotlin de Glucose For Watch ; mode compagnon G7 = Android |
| Architecture | Multi-modules Gradle, MVVM + UDF, Hilt | Isoler le bridge BLE et le calcul |
| Stockage | Room + SQLCipher, clé dans Android Keystore | Chiffré, 100 % local |
| Aliments | Table Ciqual 2025 (ANSES, Licence Ouverte Etalab 2.0), embarquée | Glucides de ~3 400 aliments, hors ligne |
| LLM local | **Gemma 4 E2B** (LiteRT-LM), seul modèle ; pas de Gemini Nano ni de LLM cloud | Conversation et ton ; jamais les chiffres |
| Réglages PDM | Saisie ou photo (ML Kit Text Recognition, on-device) | Configurer les conseils, une fois |
| Vision repas | TFLite (classif. aliments) + saisie poids | Estimation glucides |
| Voix | SpeechRecognizer offline + TextToSpeech | Interaction vocale locale |
| Graphiques | Vico (Compose) | Masqués par défaut |

## 2. Modules

```
app/                 navigation, onboarding, DI, écrans (accueil, chat, réglages)
core/model           entités (Lecture, ParametresPdm, …)
core/data            Room+SQLCipher, repositories
core/security        Keystore, consentement, effacement
feature/cgm-bridge   BLE G7 (copie isolée de GfW, écoute seule)
feature/pdm-scan     réglages PDM : saisie ou photo
feature/meal         base aliments Ciqual, quantités, portions courantes (puis favoris, photo)
feature/dose         calcul déterministe, SANS écran : sert l'assistant (100 % couvert)
feature/context      sport, soirée, alcool, risque hypo retardée
feature/assistant    conversation, rédaction amicale, puis LLM local et voix
feature/charts       graphes à la demande
```

## 3. Règles non négociables

- **L'app ne remplace ni n'imite le PDM.** Pas d'écran calculette, pas de validation façon PDM.
  Toute idée d'insuline est dite en conversation et renvoie au PDM (« à confirmer sur ton PDM »).
- **Les chiffres viennent du calcul déterministe, jamais du LLM.** `glucides / ratio I/G` ; le LLM ne fait que la mise en mots.
- **Glycémie : toujours depuis le G7**, jamais saisie à la main. Sous 70 mg/dL : aucun bolus proposé, conseil de se resucrer.
- Insuline active inconnue (pas de lien PDM) : l'assistant ne propose que la part repas ; le PDM gère la correction.
- Réponses : gabarit `observation → conseil → réassurance`, 2–3 phrases, aucun mot alarmiste (vérifié par les tests).
- Aucune permission INTERNET hors option explicite.

## 4. Phases

| # | Livrable | État |
|---|---|---|
| 0 | Squelette Gradle, modules vides, CI build + tests | Fait |
| 1 | Onboarding : consentement, avertissements, stockage chiffré | Fait (PR #40) |
| 2 | Bridge G7 porté depuis GfW | Fait (PR #41) ; service au premier plan à faire |
| 3 | Réglages PDM (saisie ou photo) pour configurer les conseils | Fait (PR #42, #44) |
| 4 | Calcul déterministe glucides → insuline, sans écran, 100 % couvert | Fait (PR #44) |
| 5 | Assistant texte : « j'ai mangé X » → poids → glucides → conseil rassurant | Fait (PR #45) |
| 6 | Repas : favoris, historique, boissons, puis photo | Partiel : « comme d'hab » invisible (#47), mémoire bornée (#48), boissons/alcools (#50, #51) ; photo à faire |
| 7 | Contexte (sport, soirée, alcool) + règles hypo retardée + notifications | Partiel : service G7 (#46), rappels repas (#49), mode Activité (#52), alertes G7 (#53, à valider sur vrai téléphone) ; hypo retardée à faire |
| D | Design : maquette conversation, tiroir, premier lancement (`design/`) | Base faite (PR #55) |
| P | Portage du design dans l'app (Compose) : thème, premier lancement, accueil, conversation, tiroir | Fait (PR #58, #59, #60) ; non vérifié sur vrai téléphone ; logo à changer |
| 8 | LLM local Gemma 4 E2B : **comprendre** les phrases libres (découpe « aliment ; quantité »), l'app vérifie, calcule et rédige | Fait (PR #69 bancs, #74 intégration) : 57/60 sur émulateur, ~1,2 s ; plusieurs aliments par phrase, cocktails recollés, analyseur en secours. Reformulation abandonnée. Non testé sur vrai téléphone |
| 8d | Gemma spécialisée (réentraînement LoRA sur la tâche de l'app) — [plan](docs/plan-gemma-specialisee.md) | À faire (branche dédiée) |
| 8e | Petite IA à nous (Gemma 3 270M / 1B entraînée pour comprendre **et** parler) — [plan](docs/plan-petite-ia.md) | Plan écrit, après 8d |
| 8b | Mode vocal : écoute → réponse lue → réécoute ; on peut lui couper la parole (écoute pendant la lecture, filtre anti-écho par les mots lus) | Fait (PR #63, #64) ; non testé sur vrai téléphone (écho haut-parleur à valider) |
| 3b | Réglages PDM : ajouter le programme basal (créneaux horaires et débit en U/h, saisi ou lu par photo du PDM). Usage à préciser ; ne modifie jamais une dose | À faire |
| 9b | Tiroir « Mes données » (retiré de la maquette, gardé pour plus tard) : info (lectures 30 j, repas 90 j, rien ne quitte le téléphone) + « Oublier mes habitudes » (efface les repas → habitudes et heures de rappel repartent de zéro) + « Tout effacer » (retour au premier lancement), avec confirmation. Jamais de liste des repas ni d'export | Plus tard |
| 6b | Bibliothèque des boissons : 620 boissons sourcées (99 IBA + 521 recettes à source citée), glucides par ingrédients (Ciqual, Open Food Facts), surnoms et fautes (« sky coca », « jagerbombs »). Dose de la recette, sans question de quantité | Fait (PR #66, #68, #69 ; #70) |
| 9 | Graphes à la demande, polish UI apaisante | À faire |

## 5. Points ouverts

1. ~~Open Food Facts vs 100 % local~~ → **100 % local** : Ciqual 2025 + extrait Open Food Facts embarqué (76 000 produits de marque vendus en France, ODbL), sans accès internet.
2. ~~Code BLE Glucose For Watch~~ → porté (phase 2).
3. **Capteurs** : seul le Dexcom G7 est pris en charge. Aucune recherche faite sur FreeStyle Libre (Abbott) pour l'instant.
4. **iOS** : hors périmètre ? (le mode compagnon G7 est spécifique Android.)
4. **LLM local** → **Gemma 4 E2B** par défaut (décidé le 2026-12-12). Licence Apache 2.0 (usage commercial permis).
   Rôle revu le 2026-12-13 : comprendre les phrases, plus reformuler (voir phase 8).
   **LLM en ligne : écarté** (2026-12-13), même avec la clé d'API de l'utilisateur (#72 fermé) : jamais payé par le projet,
   et une clé d'API ou OpenRouter reste réservé aux connaisseurs ; un abonnement ChatGPT ou Gemini ne se branche pas
   dans une autre app. L'IA reste sur le téléphone.
   Écarté : Gemini Nano (quelques téléphones haut de gamme seulement, premier plan obligatoire, quota ; à reconsidérer plus tard).
   Livraison **pour l'instant par adb** (build debug), le temps de tester qualité et vitesse sur un vrai téléphone :
   `adb push gemma-4-E2B-it.litertlm /data/local/tmp/` puis
   `adb shell run-as fr.diabetcare.confident cp /data/local/tmp/gemma-4-E2B-it.litertlm files/`.
   Sans fichier, l'assistant répond sans LLM. « Tout effacer » supprime aussi le modèle (à recopier).
   Décision après ce test : téléchargement au premier lancement (accès internet ponctuel → textes légaux v3) ou autre.
   Téléphones trop faibles : assistant actuel sans LLM. À tester : qualité du français, vitesse sur un téléphone moyen.
5. **Statut réglementaire** : une idée de dose, même en conseil, peut faire qualifier l'app de dispositif médical
   (MDR classe IIa+). Tranché provisoirement : usage personnel uniquement.
6. **Promesses des textes légaux** : « tout effacer depuis les réglages » → tiroir, section « Mes données » (efface toutes les données de l'app, avec confirmation) ; « photos non conservées » → vérifié : la photo du PDM reste en mémoire, rien n'est écrit sur le disque. Pas encore de photo de repas dans l'app.
