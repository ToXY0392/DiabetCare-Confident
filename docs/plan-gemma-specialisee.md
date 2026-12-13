# Plan 1 — Gemma spécialisée (réentraînement léger LoRA)

But : la Gemma 4 E2B déjà dans l'app, réentraînée sur la tâche de l'app, pour comprendre mieux et plus vite
les phrases libres (« deux parts de pizza et une despé ») sans consigne longue à chaque phrase.

## Point de départ (mesuré, émulateur, processeur)

- Compréhension « aliment ; quantité » avec consigne + exemples : **57/60**, ~1,2 s par phrase (PR #69).
- Erreurs restantes : cocktail découpé quand une autre chose suit, « des » compté 1, plat découpé en ingrédients.
- Reformulation : abandonnée (apport faible), on ne la réentraîne pas.

## Ce que Gemma apprend

Une seule tâche, la même qu'aujourd'hui : phrase → lignes `nom ; nombre`.
Règles de l'app apprises par l'exemple : un plat ou un cocktail reste une ligne, « des / du » n'est pas une
quantité, une part / un bol / une poignée = 1, la quantité ne vaut que pour l'aliment qui la suit.

## Étapes

1. **Données (fait par Claude, dans le dépôt)**
   - Générateur `tools/ia/generer_exemples.js` : phrases réalistes construites à partir des vraies bases
     (Ciqual, marques Open Food Facts, 620 boissons et leurs surnoms), quantités, tournures parlées, fautes
     courantes, phrases à 1–4 éléments. Réponse attendue calculée par le générateur, donc toujours juste.
   - ~3 000 paires d'entraînement, 300 de validation, et un **jeu de test séparé** : les 60 phrases du banc
     + 100 phrases nouvelles écrites à la main, jamais vues à l'entraînement.
   - Aucune donnée personnelle : rien de l'utilisateur, aucune vraie valeur PDM.
   - Échantillon de 50 paires relu par l'utilisateur avant l'entraînement.
2. **Entraînement (lancé par l'utilisateur)**
   - Notebook `tools/ia/entrainer_gemma.ipynb` pour Google Colab (GPU gratuit), d'après le tutoriel officiel
     LiteRT-LM (exemple Népali : rang 16, alpha 32, 3 passes, ~470 paires).
   - L'utilisateur ouvre le notebook et clique « Exécuter » ; durée et quota Colab à vérifier au premier essai.
   - Raison : le PC (Radeon sous Windows, pas de Python) ne permet pas l'entraînement.
3. **Conversion** en `.litertlm` dans le même notebook ; vérifier la taille du fichier obtenu
   (modèle complet ~2,6 Go aujourd'hui) et si LiteRT-LM 0.20.1 charge un adaptateur à part ou un modèle fusionné.
4. **Mesure** sur l'émulateur puis le Pixel 8a, même banc qu'aujourd'hui :
   justesse sur les 160 phrases de test, durée par phrase, mémoire.
   **Gardée seulement si elle bat la version actuelle** (57/60) sans être plus lente.
5. **Intégration** : nouveau fichier modèle, consigne raccourcie (le comportement est appris), même
   garde-fous côté app (chaque élément vérifié dans la base, analyseur en secours).

## Fichiers

- Nouveaux : `tools/ia/generer_exemples.js`, `tools/ia/entrainer_gemma.ipynb`, `data/ia/` (exemples générés,
  jeu de test).
- Modifiés : `feature/llm/Comprehension.kt` (consigne courte, nom du fichier modèle),
  `app/src/androidTest/.../BancComprehensionTest.kt` (160 phrases).

## Risques et inconnues

- Quota du GPU gratuit de Colab : peut obliger à fractionner ou à payer quelques euros (décision utilisateur).
- Format de sortie de la conversion compatible avec la version de LiteRT-LM de l'app : à vérifier à l'étape 3.
- Un modèle trop « dressé » peut mal réagir aux phrases hors sujet : le jeu de test en contient.

## Branche

`feat/gemma-specialisee`, PR vers `develop/integration`.
