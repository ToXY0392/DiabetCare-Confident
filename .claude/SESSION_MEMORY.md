# Session memory

## Vision produit (dite par l'utilisateur, 2026-12-11) — PRIORITAIRE sur PLAN.md
- Compagnon qui CONSEILLE, en conversation. Le téléphone n'est PAS un PDM : pas d'écran qui imite le PDM,
  pas de « validation » façon PDM. L'utilisateur garde et utilise son PDM (Omnipod 5, unité mg/dL).
- Scénario type : « je viens de manger un paquet de chips » → l'app demande le poids → calcule les glucides →
  répond « ~75 g de glucides, avec tes réglages ça ferait ~6 U » (si bien configurée, même chiffre que le PDM).
- Ton de l'assistant : amical, rassurant, clair, COURT (pas un pavé). Tutoiement. Rassurer quand le bolus paraît gros
  (« ça peut sembler beaucoup, c'est normal pour X g de glucides »). Jamais formel ni alarmiste.
- Glycémie : toujours depuis le G7, jamais saisie à la main.
- Le chiffre d'insuline vient du calcul déterministe ; le LLM ne fait que la mise en mots.

## État
- Phase 0 : faite.
- Phase 1 (onboarding, consentement, stockage chiffré) : fusionnée, PR #40. ChiffrementTest vert sur émulateur.
- Phase 2 (bridge G7 compagnon porté depuis GfW) : fusionnée, PR #41 (481040c).
- Phase 3 (réglages PDM + scan) : fusionnée, PR #42 (b7727c9). Conservée : sert à configurer l'app.
  - Case « J'ai comparé chaque valeur… » retirée (branche feat/calcul-dose).
- Phase 4 (calcul de dose) : PR #43 fermée (écran calculette refusé). Calcul seul remis sur `feat/calcul-dose`.
  Sans écran ni saisie manuelle de glycémie (SaisieGlycemie non reprise). Le chiffre sera donné par l'assistant.
- Phase 5 (assistant texte, scénario chips) : branche `feat/assistant-repas`, PR ouverte. Vu sur émulateur.
  Ciqual 2025 embarquée (feature/meal/assets, extracteur hors dépôt). PLAN.md, README, roadmap GitHub mis à jour.
  Suite : favoris/historique repas, boissons, LLM local (ton), voix, contexte sport/alcool.

## Non vérifié
- Réception réelle G7 + app Dexcom (critère phase 2) : téléphone physique requis.
- OCR sur un vrai écran Omnipod 5 : mise en page inconnue, analyseur testé sur textes fictifs seulement.
  Demander à l'utilisateur une photo de chaque écran de réglage (chiffres masqués).
- Unité de glycémie et nombre de segments de l'utilisateur : inconnus (les deux unités sont gérées).

## Émulateur
- adb hors PATH : `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`.
- AVD de test : `DCC_Test_API35` (Android 35 google_apis, sans Play Store), lancé `-no-window`, boot ~40 s.
  `Toxy_Phone_API36` (Play Store) ne finit pas de booter ici : ne pas l'utiliser.
- Affichage dans VS Code : boucle `adb exec-out screencap` vers un PNG ouvert avec `code -r`
  (l'utilisateur veut voir l'émulateur dans VS Code, pas dans une fenêtre externe).
- Git Bash + adb : `export MSYS_NO_PATHCONV=1` sinon `/sdcard/...` est réécrit.
- Saisie : le clavier masque les champs → fermer avec keyevent 4 (le clavier consomme Retour avant l'app).

## Prochaine étape
- Phase 4 : calculateur de dose déterministe, couverture 100 % `feature/dose`.
- Dette phase 2 : écoute G7 vivante seulement avec le processus → service au premier plan à prévoir.
  Fraîcheur (`stale`) évaluée à l'émission seulement : ne bascule pas « ancienne » écran ouvert.
- Dette UI : texte de la case de consentement non cliquable (seule la case l'est).
  Insets réglés une fois pour tous les écrans : `safeDrawingPadding()` dans MainActivity.

## Décisions
- Avertissements : « usage personnel, non certifié dispositif médical » (point ouvert 5 tranché provisoirement).
- Consentement versionné : `VERSION_AVERTISSEMENTS_COURANTE` (core/model) ; incrémenter si le texte change.
- Code GfW repris tel quel, noms conservés (`GlucoseReading`, `GlucoseFreshness`) ; GfW est GPL-3.
  Seule modif : callback `G7CompanionListener.onNewReading(sensorName, reading)` + tag de log — validée par l'utilisateur.
- Clone GfW : `C:\Dev\Glucose-For-Watch`. BLE source : `mobile/src/main/java/com/glucoseforwatch/mobile/ble`.
- Écoute G7 démarrée seulement après consentement + permission BLUETOOTH_CONNECT.
- Tests DAO sous Robolectric sur Room non chiffrée (SQLCipher natif indisponible en JVM).
- Paramètres PDM : journal append-only (dernière ligne fait foi), glycémies stockées en mg/dL, segments encodés en texte.
- Enregistrement des paramètres seulement après la case « J'ai comparé chaque valeur à l'écran de mon PDM ».
- ML Kit text-recognition embarqué (hors ligne) ; INTERNET / ACCESS_NETWORK_STATE retirés via `tools:node="remove"`.
- Jamais de vraies valeurs PDM dans le dépôt (public) : tests en valeurs fictives.

## Pièges
- Hilt 2.61 + Kotlin 2.5 : forcer `kotlin-metadata-jvm` 2.5 dans `ksp` et `annotationProcessor` (app/build.gradle.kts).
- Room : schéma non exporté → toute migration doit reproduire le SQL exact de Room ; tests de migration
  dans LectureDaoTest (1→2) et ParametresPdmDaoTest (2→3).
- CI : téléchargements Maven Central parfois en échec (KSP, Robolectric) → relancer le job.
- Build complet local ~10 min : lancer en arrière-plan.
- Pas de Python sur le PC ; commit multi-ligne via Bash (heredoc), pas PowerShell.
- `bin/` (artefacts IDE) ignoré.

## 2026-12-11 — suite (PR #46 à #53 fusionnées)
- #46 service G7 au premier plan (notif imposée par Android, gardée) ; fraîcheur réévaluée toutes les 5 min.
- #47 historique repas invisible (« comme la dernière fois », « comme d'hab ») — JAMAIS d'écran journal.
- #48 mémoire bornée : repas 90 j (dernier par aliment gardé), lectures 30 j.
- #49 rappels avant heures de repas apprises (≥3 jours, 15 min avant, 1 par créneau, interrupteur accueil).
- #50/#51 alcools Ciqual + alias cocktails, boissons en cl ; #52 sport = « mode Activité » seulement, sans mémoire.
- #53 alertes G7 : ↓ et ≤90 / ↑ et ≥250, 1 par épisode, rien sous 70 (Dexcom). À valider sur vrai téléphone.
- Règles user : pas de journal, pas anxiogène, l'assistant ne parle pas s'il n'est pas sollicité (sauf rappels repas/alertes).
- Suite : LLM local pour le ton (#28/#34), puis voix (#30). Pas encore testé : vrai G7, OCR Omnipod réel.

## 2026-12-11 soir — branche design/interface-chat (maquette uniquement, rien dans l'app)
- Maquette design/maquette-chat.html (servie par node sur 127.0.0.1:8766, script dans le scratchpad) :
  cadre smartphone + tailles, glycémie centrée en haut, saisie en bas, pas de réponses suggérées,
  10 formulations « Tu grignotes quoi ? », réponse par photo (chips / assiette), bilan = insuline + glucides.
- Soirée : London Mule, Jägerbomb, Jäger pur (recettes et étiquettes réelles), quantité en verres,
  langage de soirée tolérant (« du jager » = Jägerbomb), prévention alcool seulement en fin.
- Tiroir : capteur G7, Réglages PDM (calculateur complet + programme basal en escalier), rappels, apparence Clair/Sombre.
- Premier lancement : consentement (médical, données, CGU brouillon) → prénom → capteur (Dexcom G7 seul) → PDM (Plus tard) → « Bonsoir, prénom ».
- Vraies valeurs PDM de l'utilisateur : data/perso/donnees-perso.json, IGNORÉ par git, jamais dans le dépôt.
- Plan : 3b basal, 6b bibliothèque cocktails, 8b mode vocal avec coupure de parole, 9b « Mes données » (plus tard).
- Règles : un seul onglet Chrome pour la maquette ; rester sur la maquette tant que l'utilisateur ne demande pas le portage.
- Suite : poursuivre le design (premier lancement à affiner), puis portage dans l'app quand l'utilisateur le décide.

## 2026-12-12 — PR #55 fusionnée (8a2c410, merge classique)
- Premier lancement : bienvenue (bille en grand, « DiabetCare Confident », accroche « Vivre avec son diabète, simplement. »,
  bouton Commencer) → 3 textes légaux en page entière, l'un après l'autre (« 1 sur 3 »), au VOUVOIEMENT,
  bouton « Faites défiler pour continuer » → « J'accepte » une fois lu jusqu'en bas. Plus de cases ni de bouton « Lire ».
  « Tu » à partir de l'écran prénom. Étapes : 0 bienvenue, 1 textes, 2 prénom, 3 capteur, 4 PDM.
- Textes légaux rédigés (avertissement médical, « Vos données », CGU 7 articles, à relire par un juriste).
  Promesses pas encore tenues par l'app : « tout effacer depuis les réglages », « photos non conservées » (non vérifié).
- design/planche.html : 1 écran interactif pour le premier lancement + accueil, chips, photo, soirée, tiroir
  (maquette-chat.html#ecran ouvre un état). Servie par `npx http-server -a 127.0.0.1 -p 8766 -c-1` depuis design/.
- README refait sur le modèle de Glucose For Watch.
- Portage du design fait (PR #58 thème + premier lancement, #59 accueil/conversation/tiroir, #60 bille) :
  prénom en base chiffrée (table `profil`, migration 4→5), consentement v2, apparence Clair/Sombre (SharedPreferences),
  « Grignotage »/« Repas » posent une question. Logo (bille) va changer. Pas vu sur vrai téléphone.
- IA locale : Gemma 4 E2B seul (LiteRT-LM), décidé ; phase 8 en cours.
- Émulateur : le montrer AVEC sa fenêtre (jamais un PNG) ; `adb -s emulator-5554` (Pixel Watch aussi branchée) ;
  écriture au stylet désactivée sur l'AVD (`settings secure stylus_handwriting_enabled 0`).
- Règles user durcies : AUCUNE initiative (ne faire que ce qui est demandé), ne jamais jouer l'animation ni quitter
  la planche, un seul onglet. Dictée vocale : bruits parasites possibles → demander si une phrase paraît hors sujet.

## 2026-12-12 soir — vocal, Gemma, premier test sur vrai téléphone
- Fusionnées : #62 Gemma 4 E2B (reformule, garde-fou chiffres), #63 mode vocal (reco sur l'appareil + TTS + réécoute),
  #64 coupure de parole (écoute pendant la lecture, filtre anti-écho par mots lus), #65 « Tout effacer » (tiroir,
  section « Mes données », clearApplicationUserData) + plan. Photos PDM : en mémoire seulement (vérifié).
- PR #66 OUVERTE (branche feat/marques-photo-bolus), CI non surveillée, pas fusionnée (user : « on arrête ») :
  extrait Open Food Facts embarqué (75 983 produits FR, glucides, scans ≥ 5, flag boisson, ODbL cité dans README),
  Ciqual prioritaire à égalité, « redbull » → Red Bull ; photo unique de l'écran « Bolus » Omnipod 5 remplit
  cible, corriger si sup., ratio, facteur, durée (boutons Scanner par champ retirés).
- Téléphone réel : Pixel 8a (`41031JEKB03416`), 8 Go RAM. Pixel Watch 2 aussi connectée en adb sans fil.
  Modèle Gemma copié dans l'app : `adb push` vers /data/local/tmp puis `run-as fr.diabetcare.confident cp … files/`
  (MSYS_NO_PATHCONV=1 obligatoire). Fichier local : scratchpad/gemma (temporaire). Source :
  huggingface.co/litert-community/gemma-4-E2B-it-litert-lm, fichier gemma-4-E2B-it.litertlm (2,59 Go, Apache 2.0).
- Vu sur téléphone : G7 en direct OK (268 →). Premier lancement, prénom OK.
- Retours utilisateur (problèmes ouverts) :
  1. Gemma lent et « merdique » : reformule de façon confuse, n'apporte aucune compréhension. Proposé : le désactiver
     pour l'instant, retenter plus tard (consigne revue, GPU). Non décidé.
  2. « vodka redbull » non compris (un seul aliment par phrase, repose la même question) → phase 6b cocktails, priorité.
  3. Photo Bolus : la durée d'action n'est pas reprise (cause inconnue : besoin du texte OCR réel, proposé de le logger
     en debug). Non fait.
  4. Bolus maximum : « chacun son choix » → le rendre facultatif (modèle, migration 5→6, calcul, assistant, formulaire).
     Plan présenté, NON validé.
  5. L'utilisateur : « si l'IA et l'app ne sont pas plus performantes, elle est inutile » → priorité à la compréhension
     (cocktails, marques, phrases libres), pas au ton.
- Textes légaux citent encore seulement Ciqual (changer = nouvelle version à ré-accepter).
- Vraies photos PDM de l'utilisateur (écran Bolus, basal, programmes basaux) : dans le dossier images de la session
  497eaad5 (Temp\claude\…\images\4-6.jpg), jamais dans le dépôt.

## 2026-12-13 — boissons, retour PDM, Gemma
- Fusionnées : #66 (marques OFF, photo Bolus, bouton retour PDM), #68 (boissons sourcées ; #67 fermée seule à la
  suppression de sa branche de base → recréée en #68 : NE PAS supprimer la base d'une PR empilée avant de la recibler).
- Boissons : data/boissons/cocktails.csv (620, 0 « déduite »), générateur tools/boissons/generer.js →
  assets/boissons_glucides.csv (619, codes 900000+). Boisson de la liste = dose de la recette, JAMAIS de question
  de quantité ; affichée « un verre » (volume inconnu si « compléter »). Surnom = nom exact d'une boisson → cette boisson.
  Soju, Smirnoff Ice non ajoutés (sources contradictoires).
- Retour sur Réglages PDM : quitte le scan, sinon enregistre si valide, sinon affiche les erreurs (vu sur émulateur).
- Réglages perso : data/perso/donnees-perso.json (ignoré). bolusMax = 20. Maquette servie depuis la RACINE du dépôt :
  http://127.0.0.1:8766/design/planche.html.
- Travail Gemma sur `develop/integration` (mise à jour avec main le 13/12 ; branche protégée, push admin contourne).
  Consigne avec 6 exemples (EXEMPLES, testés contre le GardeFou), température 0,2. Banc : app/src/androidTest
  BancGemmaTest (lancer par `am instrument`, PAS connectedAndroidTest qui désinstalle l'app et le modèle) →
  files/banc_gemma.tsv. Modèle local : C:\Users\Utilisateur\Models\gemma4 ; copie dans l'app par
  `adb exec-in run-as fr.diabetcare.confident sh -c 'cat > files/…' < fichier` (pas de place pour /data/local/tmp + copie).
  Résultat banc émulateur (123 phrases, consigne + exemples, temp 0,2) : 122 gardées (chiffres intacts), 1 refusée
  (1re phrase : 13,6 s, chargement du modèle > délai 12 s), ~3,1 s/phrase, 21 inchangées. Défaut vu : « ça compte
  autour de » (grammaire) ; apport de Gemma faible.
- KSP : builds avec "-Pksp.incremental=false" (cache cassé).

## 2026-12-13 soir — Gemma comprend, plans d'IA spécialisée
- Fusionnées dans develop/integration : #69 (bancs Gemma), #73 (roadmap), #74 (Gemma comprend, plusieurs aliments),
  #75 (doc sans clé d'API). Puis develop/integration → main (gros push demandé par l'utilisateur).
- Gemma ne REFORMULE plus (code supprimé). Elle découpe la phrase en « nom ; nombre » (feature/llm Comprehension.kt,
  MoteurGemma.kt, préchargé à l'ouverture de la conversation, délai 8 s). L'assistant vérifie chaque élément dans la
  base, recolle les cocktails (whisky + coca), demande les quantités manquantes une à une, un seul bilan.
  Banc compréhension (BancComprehensionTest, 60 phrases) : 57/60, ~1,2 s/phrase sur émulateur.
- Défauts connus : « deux parts de pizza » → le nombre est perdu si l'aliment n'a pas de portion type (pizza,
  croissant : poids demandé) ; « pâtes » seul → pâtes SÈCHES (glucides très surestimés), à corriger.
- DÉCIDÉ : aucune IA en ligne, aucune option clé d'API / OpenRouter, même cachée (#72 fermé). IA sur le téléphone seulement.
- Plans écrits : docs/plan-gemma-specialisee.md (LoRA sur Gemma 4 E2B, entraînement Colab lancé par l'utilisateur) et
  docs/plan-petite-ia.md (Gemma 3 270M/1B entraînée pour comprendre ET parler, après le plan 1).
- Prochaine étape : plan 1 sur la branche dédiée feat/gemma-specialisee (vers develop/integration).
- Rien testé sur le Pixel 8a dans cette session.
- Stashes abandonnés en local (maquette écran IA, canal notif, suppression PDM) : suppression à confirmer par l'utilisateur.
