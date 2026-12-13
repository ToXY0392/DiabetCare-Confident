# Session memory (condensée le 2026-12-13 ; historique complet dans git)

## Vision (dite par l'utilisateur) — PRIORITAIRE sur PLAN.md
- Compagnon qui conseille en conversation, pas un PDM (l'utilisateur garde son Omnipod 5, mg/dL).
- Ton : amical, rassurant, court, tutoiement (textes légaux au vouvoiement). Ni journal, ni anxiogène.
- Glycémie toujours depuis le G7. Insuline = calcul déterministe ; le LLM ne calcule jamais.
- IA sur le téléphone seulement : ni IA en ligne ni clé d'API.
- Priorité : la compréhension (cocktails, marques, phrases libres), pas le ton.

## État
- App : onboarding, réglages PDM + photo Bolus, assistant texte et vocal, boissons/marques, G7, rappels, alertes.
- Gemma 4 E2B découpe la phrase en « nom ; nombre » (feature/llm), ne reformule plus. Banc 57/60, ~1,2 s (émulateur).
- Maquette : design/planche.html, servie depuis la racine (127.0.0.1:8766).

## En cours : docs/plan-gemma-specialisee.md (branche feat/gemma-specialisee, non commitée)
- Étape 1 faite : `node tools/ia/generer_exemples.js` → data/ia (3000 + 300 ; test à part : 60 du banc + 100).
  echantillon.md à relire par l'utilisateur.
- Étape 2, essai lancé sur Colab gratuit (13/12) : LoRA E2B sur T4 OK (200 ex., perte validation 0,107→0,042) ;
  conversion .litertlm TUÉE faute de RAM (~13 Go) après 1 h. Choix utilisateur attendu : 270M (recommandé),
  Kaggle ou Colab payant. Scripts : tools/ia/entrainer_gemma.{ipynb,py} (Drive plein : utiliser notebooks/empty.ipynb).
- 270M choisi (copie unsloth, conditions Gemma acceptées par l utilisateur) : tools/ia/entrainer_270m.py, essai 13/12 :
  68/100 sur test_nouvelles (avant conversion), model.litertlm 293 Mo, 23 min. Dernière passe dégradée (perte 0,11).
  2e essai (lr 2e-4, meilleure passe, 6000 ex., lot 16 ; lot 32 = GPU saturé) : 88/100, 293 Mo, 30 min.
  Session Colab expirée : modèle PERDU. Relance refusée : quota GPU Colab gratuit épuisé. Réessayer plus tard ;
  accord utilisateur DONNÉ pour télécharger model.litertlm (293 Mo) dès qu il est prêt (mettre files.download en file).
- Référence mesurée (émulateur, tools/ia/noter.js) : E2B actuelle 68/100 sur les mêmes phrases (270M : 88/100).

## Problèmes ouverts (vérifier dans le code avant d'agir)
- Corrigés le 13/12 (branche fix/quantites-reglages, tests unitaires, PAS vus sur appareil) : féculents cuits par
  défaut, nombre rappelé sans portion type, « 11O » lu 110 sur la photo Bolus, bolus max prérempli à 20.
- Photo Bolus, durée d action : lue sur la capture du 12/12 (test OCR émulateur) ; à revérifier avec l appareil.
- « Correction inverse » (dose réduite sous la cible) et « Glucose minimum » (70) : gérés, tests unitaires seuls ; à comparer une fois au PDM.
- Textes légaux ne citent que Ciqual (changer = nouvelle version à accepter).
- Stashes locaux abandonnés : suppression à confirmer.
- Rien testé sur Pixel 8a depuis le 12/12 ; alertes G7 à valider en réel.

## Appareils
- adb : `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` ; Git Bash : `export MSYS_NO_PATHCONV=1`.
- Émulateur : AVD `DCC_Test_API35`, avec sa fenêtre ; `adb -s emulator-5554` (montre aussi branchée).
- Pixel 8a `41031JEKB03416`.
- Modèle : C:\Users\Utilisateur\Models\gemma4 → `adb exec-in run-as fr.diabetcare.confident sh -c 'cat > files/…' < f`.
- Bancs : `am instrument`, JAMAIS connectedAndroidTest (désinstalle l'app et le modèle).

## Pièges
- Gradle : `-Pksp.incremental=false` ; build complet ~10 min (arrière-plan) ; CI Maven parfois à relancer.
- Hilt : forcer `kotlin-metadata-jvm` dans `ksp` et `annotationProcessor` (app/build.gradle.kts).
- Room : schéma non exporté → migration = SQL exact de Room, avec test.
- PR empilée : recibler avant de supprimer la branche de base.
- Pas de Python ; commit multi-ligne via Bash (heredoc).
- Jamais de vraies valeurs PDM dans le dépôt public (data/perso/ ignoré).
