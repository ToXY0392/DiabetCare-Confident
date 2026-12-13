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

## État au 13/12/2026 : essai fait, plan 1 en pause

- **Données faites** : `tools/ia/generer_exemples.js` → 6 000 exemples d'entraînement, 300 de validation ;
  test tenu à l'écart : les 60 phrases du banc + 100 phrases nouvelles (`data/ia/`).
  Échantillon (`data/ia/echantillon.md`) pas encore relu par l'utilisateur.
- **Entraînement LoRA de Gemma 4 E2B** : passe sur un GPU T4 gratuit (essai court, 200 exemples).
- **Conversion `.litertlm` : échec**, mémoire vive de Colab gratuit saturée après environ une heure.
- **Correction** : la première version de ce plan citait un tutoriel officiel LoRA pour Gemma 4 E2B
  (exemple népalais). Il n'a pas été trouvé. Les exemples officiels consultés sont : E2B en entraînement
  complet sur TPU, LoRA sur Gemma 4 E4B (GPU A100 conseillé) et sur FunctionGemma 270M (T4).

## Pour reprendre le plan 1

Il faut une machine avec plus de mémoire vive pour la conversion (Colab payant, ou autre service à vérifier) :
décision de l'utilisateur. Ensuite : entraînement complet, conversion, mesure sur l'émulateur puis le Pixel 8a.
**Gardée seulement si elle bat la version actuelle** (57/60) sans être plus lente.
En attendant, le plan 2 (petit modèle) a été essayé : voir [plan-petite-ia.md](plan-petite-ia.md).

## Fichiers

- Nouveaux : `tools/ia/generer_exemples.js`, `tools/ia/entrainer_gemma.{ipynb,py}`, `data/ia/` (exemples générés,
  jeu de test).
- Modifiés : `feature/llm/Comprehension.kt` (consigne courte, nom du fichier modèle),
  `app/src/androidTest/.../BancComprehensionTest.kt` (160 phrases).

## Risques et inconnues

- Quota du GPU gratuit de Colab : atteint le 13/12 après trois essais.
- Format de la conversion compatible avec la version de LiteRT-LM de l'app : toujours à vérifier.
- Un modèle trop « dressé » peut mal réagir aux phrases hors sujet : le jeu de test en contient.

## Branche

`feat/gemma-specialisee`, PR vers `develop/integration`.
