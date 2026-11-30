# Suivi des phases

| Phase | Contenu | État |
|---|---|---|
| 1 | Projet, architecture, navigation, interface | ✅ Terminée |
| 2 | Profil utilisateur et configuration initiale | ✅ Terminée |
| 3 | Base de données Room et bibliothèque d'exercices (150+) | ✅ Terminée |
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

## Phase 3 — livré et vérifié

- **Schéma Room v2** : 11 entités — `UserProfile`, `FitnessGoal`, `Exercise`, `WorkoutPlan`,
  `WorkoutSchedule`, `WorkoutSession`, `ExerciseSet`, `PersonalRecord`, `RecoveryLog`, `BodyMeasurement`,
  `UserPreferences` (préférences d'entraînement et consentements). Clés étrangères (cascade sur les séries,
  `SET_NULL` pour garder l'historique quand un programme est supprimé, `RESTRICT` pour ne jamais perdre
  un exercice utilisé), index, contraintes d'unicité (une série par position, un record par type, un journal par jour).
- **Migration automatique 1 → 2** validée contre le schéma exporté, avec conservation du profil.
- **153 exercices** en français (78 musculation, 14 gainage, 24 cardio, 37 mobilité/étirements/stabilité) :
  nom français et anglais, description, muscle principal et secondaires, difficulté, matériel, 3 à 5 étapes,
  erreurs fréquentes, variante simplifiée et avancée, séries/répétitions ou durée, repos, schéma de mouvement
  et articulations sollicitées (pour le moteur de la phase 4).
- Catalogue généré et **validé** par `tools/exercise_catalog/generate.py` ; installé et mis à jour
  automatiquement sans toucher aux exercices personnels ni à ceux présents dans l'historique.
- **Bibliothèque** : recherche tolérante aux accents (français et anglais), filtres catégorie, muscle,
  matériel (tout / mon matériel / sans matériel), difficulté, réinitialisation.
- **Fiche exercice** : illustration vectorielle des muscles (face/dos), recommandation de départ, exécution,
  erreurs, variantes cliquables, **avertissement si l'exercice sollicite une zone signalée** dans les limitations,
  matériel manquant d'après le profil.
- **Exportation des données** (JSON lisible, champs chiffrés exportés en clair pour l'utilisateur) via le
  sélecteur de fichiers Android — aucune permission de stockage.
- Correction : sur tablette et en paysage (rail de navigation), le bas des listes ne passe plus sous la barre système.
- Tests : 95 tests (filtres, DAO, contraintes, migration, catalogue réel, export, bibliothèque, fiches, tablette).

## Limites connues de la phase 3

- Pas de photos ni de vidéos : illustrations schématiques dessinées dans l'application (choix validé).
- Création d'exercices personnels : la base la prévoit, l'écran viendra plus tard.
- La recommandation de séries et répétitions d'une fiche est une valeur de départ ; l'adaptation
  personnalisée arrive avec le moteur (phase 4).

## Phase 2 — livré et vérifié

- **Assistant de premier lancement** en 8 étapes : bienvenue et confidentialité, à propos de vous
  (prénom facultatif, âge, taille, poids, sexe facultatif), niveau et expérience, activités pratiquées,
  objectifs multiples ordonnés par priorité, disponibilités (jours, séances par semaine, durée 15 à 60 min),
  lieu et matériel, préférences, limitations physiques facultatives, récapitulatif modifiable.
- Validation par étape avec messages d'erreur clairs (âge 14–100 ans, taille 100–250 cm, poids 30–300 kg,
  au moins un objectif et une journée).
- **Ne remplit jamais systématiquement toutes les journées** : séances suggérées = jours disponibles − 1
  dès 3 jours, plafonnées selon le niveau (3 / 4 / 5) ; modifiable par l'utilisateur.
- **Profil modifiable** section par section depuis l'écran Profil.
- Accueil personnalisé (prénom, objectif principal, séances, durée, lieu).
- **Room** : entités `UserProfile` et `FitnessGoal` (clé étrangère, cascade, index unique), schéma exporté
  (`core/database/schemas`), test de migration, aucune migration destructive.
- **Chiffrement** des limitations physiques (AES-256-GCM, clé non exportable dans l'Android Keystore) ;
  si la clé est perdue, le profil reste lisible sans les limitations.
- **Suppression de toutes les données** (profil, préférences, clé) avec confirmation → retour à l'assistant.
- Tests : 57 tests (validation, DAO, migration, chiffrement, dépôt, parcours complet de l'assistant,
  erreurs, édition, suppression, navigation, tailles d'écran) + captures d'écran de l'assistant.

## Limites connues de la phase 2

- Le brouillon de l'assistant n'est pas conservé si Android ferme l'application en arrière-plan pendant
  la saisie (il faut recommencer l'assistant).
- Le chiffrement Keystore réel n'est vérifiable que sur appareil : les tests valident l'algorithme avec une clé JCE.
- L'exportation des données arrive en phase 3.

## Limites connues de la phase 1

- Les écrans autres qu'Accueil, Profil et Paramètres affichent le contenu prévu et la phase de livraison.
- Les chaînes d'interface sont dans le code Kotlin (français uniquement) ; extraction vers `strings.xml` prévue.
- APK release non signé (signature en phase 10) ; l'APK debug est installable.
- Pas de test instrumenté sur émulateur ou appareil réel (environnement de build sans émulateur).
