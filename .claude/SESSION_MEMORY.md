# Session memory

## État
- Phase 0 : faite.
- Phase 1 (onboarding, consentement, stockage chiffré) : fusionnée, PR #40 (b566935).
  - Reste : `ChiffrementTest` (androidTest, core/data) jamais exécuté — appareil/émulateur requis (`adb` absent du PC).

## Prochaine étape
- Exécuter `./gradlew :core:data:connectedAndroidTest` sur appareil pour valider le critère phase 1.
- Phase 2 : bridge G7 depuis Glucose For Watch (cloner `ToXY0392/Glucose-For-Watch`, cf. PLAN.md point ouvert 2).

## Décisions
- Avertissements : « usage personnel, non certifié dispositif médical » (point ouvert 5 tranché provisoirement).
- Consentement versionné : `VERSION_AVERTISSEMENTS_COURANTE` (core/model) ; incrémenter si le texte change.
- Tests DAO sous Robolectric sur Room en mémoire non chiffrée (SQLCipher natif indisponible en JVM).

## Pièges
- Hilt 2.61 + Kotlin 2.5 : forcer `kotlin-metadata-jvm` 2.5 dans `ksp` et `annotationProcessor` (app/build.gradle.kts).
- CI : téléchargements Maven Central parfois en échec (KSP, Robolectric) → relancer le job.
- Pas de Python sur le PC ; commit multi-ligne via Bash (heredoc), pas PowerShell.
- `bin/` (artefacts IDE) ignoré.
