# Plan 2 — Notre petite IA (modèle miniature, entraîné pour l'app)

But : une IA à nous, petite et rapide, qui **comprend** les phrases et **sait parler** dans le ton de l'app,
sur n'importe quel téléphone. Plan de secours si Gemma 4 E2B (2,6 Go) est trop lourde ou trop lente
sur les téléphones visés, ou si on veut une IA qui converse.

## Base choisie

**Gemma 3 270M** (version miniature de Gemma), avec en réserve **Gemma 3 1B**.
- Google publie un tutoriel officiel « réentraîner Gemma 270M puis la déployer sur le téléphone »
  (conversion `.litertlm` avec LiteRT Torch) ; versions prêtes chez litert-community
  (`gemma-3-270m-it`, `Gemma3-1B-IT`).
- Taille et vitesse réelles sur téléphone : **à mesurer**, non vérifiées.
- Licence : conditions Gemma, à relire avant intégration.

Un modèle aussi petit ne sait presque rien par lui-même : tout ce qu'il saura vient de l'entraînement.
D'où un entraînement complet (pas seulement LoRA) et beaucoup d'exemples.

## Ce qu'elle apprend (deux tâches)

1. **Comprendre** : phrase → lignes `nom ; nombre` (même format que Gemma aujourd'hui, l'app vérifie tout).
2. **Parler** : à partir des faits calculés par l'app (aliments, glucides, dose, question à poser),
   écrire une réponse courte, tutoiement, ton rassurant, jamais alarmiste, **mêmes chiffres** (garde-fou
   côté app : réponse rejetée si un nombre change, phrase de l'app gardée).
   Elle ne calcule jamais rien : la dose reste celle du calcul déterministe.

## Étapes

1. **Données (fait par Claude)**
   - Compréhension : le même générateur que le plan 1 (bases Ciqual, marques, boissons), mais plus
     d'exemples (~20 000) puisque le modèle part de presque rien.
   - Parole : toutes les situations de l'assistant (question de quantité, bilan, plusieurs aliments,
     alcool, sport, hypo, aliment inconnu…) × variations, réponses écrites dans le ton validé par
     l'utilisateur (règles « pas anxiogène », pas de journal, pas de conseil médical en plus).
   - Jeu de test séparé, jamais vu à l'entraînement, + relecture d'un échantillon par l'utilisateur.
2. **Entraînement** : notebook Colab (GPU), lancé par l'utilisateur. 270M d'abord (rapide), 1B si la
   qualité ne suffit pas.
3. **Conversion** `.litertlm` (tutoriel officiel), quantification pour réduire la taille.
4. **Mesure** sur émulateur et Pixel 8a, comparée à Gemma 4 E2B :
   - compréhension : justesse sur le jeu de test ;
   - parole : chiffres intacts (100 % exigé), ton relu par l'utilisateur sur 50 réponses ;
   - taille du fichier, durée par phrase, mémoire.
5. **Choix** : on garde le meilleur compromis (Gemma spécialisée, petite IA, ou les deux selon le téléphone).
6. **Intégration** : même interface `Comprehension` que Gemma ; la parole passe par le garde-fou des chiffres.

## Fichiers (prévisionnel)

- Nouveaux : `tools/ia/generer_dialogues.js`, `tools/ia/entrainer_petite_ia.ipynb`, `data/ia/dialogues/`.
- Modifiés : `feature/llm` (choix du modèle, garde-fou des chiffres réintroduit pour la parole),
  `feature/assistant` (faits → phrase), `ChatScreen.kt`, bancs `androidTest`.

## Risques et inconnues

- Qualité du français d'un modèle de 270M : inconnue tant qu'on n'a pas mesuré ; 1B en réserve.
- Volume d'exemples de « parole » à écrire : c'est la partie longue.
- Distribution du modèle (fichier sur le téléphone) : même question ouverte que Gemma (#34).

## Branche

`feat/petite-ia`, après le plan 1 (il réutilise son générateur et son banc).
