# Session memory

## État
- Phase 0 : faite.
- Phase 1 (onboarding, consentement, stockage chiffré) : fusionnée, PR #40.
- Phase 2 (bridge G7 compagnon porté depuis GfW) : fusionnée, PR #41 (481040c).
- Phase 3 (scan PDM + validation + saisie manuelle) : fusionnée, PR #42 (b7727c9).
  - Vu sur émulateur : saisie, validation, persistance, ouverture caméra, capture + OCR (« aucun texte lu », aperçu noir).
  - 6 paramètres Omnipod 5 : ratio I/G, facteur de correction, cible, corriger au-dessus de, durée d'action, bolus max.
- Phase 4 (calculateur de dose déterministe) : branche `feat/phase-4-dose`, PR ouverte. Kover 100 % lignes+branches sur feature/dose (CI).
  - Vu sur émulateur : 60 g + 220 mg/dL → 7 U (5 + 2) ; glycémie 60 → aucune dose.

## Vérifié
- ChiffrementTest (critère phase 1) : vert sur émulateur DCC_Test_API35 le 2026-12-11.

## Non vérifié
- Réception réelle G7 + app Dexcom (critère phase 2) : téléphone physique requis.
- OCR sur un vrai écran Omnipod 5 : mise en page inconnue, analyseur testé sur textes fictifs seulement.
  Demander à l'utilisateur une photo de chaque écran de réglage (chiffres masqués).
- Unité de glycémie de l'utilisateur : mg/dL (PDM). Nombre de segments : inconnu.
  Saisie à la main contrôlée (SaisieGlycemie, 20–600 mg/dL) : « 1,8 » → message g/L, aucune dose.

## Émulateur
- adb hors PATH : `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`.
- AVD de test : `DCC_Test_API35` (Android 35 google_apis, sans Play Store), lancé `-no-window`, boot ~40 s.
  `Toxy_Phone_API36` (Play Store) ne finit pas de booter ici : ne pas l'utiliser.
- Affichage dans VS Code : boucle `adb exec-out screencap` vers un PNG ouvert avec `code -r`
  (l'utilisateur veut voir l'émulateur dans VS Code, pas dans une fenêtre externe).
- Git Bash + adb : `export MSYS_NO_PATHCONV=1` sinon `/sdcard/...` est réécrit.
- Saisie : le clavier masque les champs → fermer avec keyevent 4 (le clavier consomme Retour avant l'app).

## Prochaine étape
- Phase 5 : repas — base aliments locale, favoris, boissons, puis photo (point ouvert 1 : Open Food Facts vs 100 % local).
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
- Dose : écran dans `app/dose` (pas dans feature/dose) pour garder feature/dose 100 % testable. Pas de `!!` dans le calcul (branches non couvrables).
- Dose : insuline active non modélisée ; « bolus récent » (durée d'action) → pas de correction. Hypo < 70 mg/dL → aucune dose.
  Arrondi vers le bas au 0,05 U, plafond bolus max, pas de correction négative.
