# Suivi des phases

| Phase | Contenu | État |
|---|---|---|
| 1 | Projet, architecture, navigation, interface | ✅ Terminée |
| 2 | Profil utilisateur et configuration initiale | ✅ Terminée |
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
