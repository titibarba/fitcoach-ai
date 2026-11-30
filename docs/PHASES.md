# Suivi des phases

| Phase | Contenu | État |
|---|---|---|
| 1 | Projet, architecture, navigation, interface | ✅ Terminée |
| 2 | Profil utilisateur et configuration initiale | À faire |
| 3 | Base de données Room et bibliothèque d'exercices (150+) | À faire |
| 4 | Moteur de programmation, planification, calendrier | À faire |
| 5 | Séance en cours, chronomètre, minuteur, reprise après fermeture | À faire |
| 6 | Historique et statistiques (graphiques) | À faire |
| 7 | Assistant IA (texte + voix) et serveur intermédiaire | À faire |
| 8 | Récupération et Health Connect | À faire |
| 9 | Nutrition | À faire |
| 10 | Tests complets, signature, APK/AAB de publication | À faire |

## Phase 1 — livré et vérifié

- Projet Gradle multi-modules : `app`, `core:model`, `core:designsystem`, `core:datastore`.
- Hilt, Navigation Compose, Material 3, DataStore configurés.
- 12 écrans reliés par la navigation ; barre inférieure sur téléphone, rail sur tablette et en paysage.
- Thème « Volt & Graphite » clair et sombre, couleurs dynamiques facultatives (Android 12+).
- Paramètres **fonctionnels et persistés** : thème (système / clair / sombre), couleurs dynamiques,
  écran maintenu allumé pendant l'entraînement (appliqué sur l'écran Entraînement).
- Icône adaptative (avec icône monochrome Android 13).
- Sauvegarde cloud automatique désactivée (confidentialité).
- Tests : 16 tests (DataStore, navigation de bout en bout, formulaire Paramètres, 4 tailles d'écran)
  + génération de captures d'écran réelles.
- Lint sans erreur ; build release R8 et AAB générés.

## Limites connues de la phase 1

- Les écrans autres qu'Accueil, Profil et Paramètres affichent le contenu prévu et la phase de livraison.
- Les chaînes d'interface sont dans le code Kotlin (français uniquement) ; extraction vers `strings.xml` prévue.
- APK release non signé (signature en phase 10) ; l'APK debug est installable.
- Pas de test instrumenté sur émulateur ou appareil réel (environnement de build sans émulateur).
