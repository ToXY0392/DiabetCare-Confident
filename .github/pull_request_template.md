## Quoi / pourquoi

<!-- Une ou deux phrases. Lier le ticket : Closes #… -->

## Checklist sécurité

- [ ] Aucune donnée de santé réelle (glycémie, paramètres PDM, photos) dans le code, les tests ou captures
- [ ] Aucun accès réseau ajouté (ou opt-in explicite documenté)
- [ ] Toute estimation de dose rappelle que **le PDM reste l'unique décisionnaire**
- [ ] Les valeurs extraites (OCR, photo) passent par une validation explicite
- [ ] Notifications au format observation → conseil → réassurance
- [ ] `feature/dose` touché → tests unitaires ajoutés

## Vérification

- [ ] `./gradlew build` vert en local
