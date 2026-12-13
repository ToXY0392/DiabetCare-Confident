## Quoi / pourquoi

<!-- Une ou deux phrases. Lier le ticket : Closes #… -->

## Checklist sécurité

- [ ] Aucune donnée de santé réelle (glycémie, paramètres PDM, photos) dans le code, les tests ou captures
- [ ] Aucun accès réseau ajouté (ou opt-in explicite documenté)
- [ ] Aucun écran qui imite le PDM ; toute idée d'insuline est dite en conseil et renvoie au PDM
- [ ] Les chiffres viennent du calcul déterministe, jamais du LLM
- [ ] Messages : observation → conseil → réassurance, courts, amicaux, jamais alarmistes
- [ ] `feature/dose` touché → couverture Kover toujours à 100 %

## Vérification

- [ ] `./gradlew build` vert en local
