# Architecture technique — FitCoach AI

## 1. Principes

- **Hors ligne d'abord.** Profil, programme, séances, historique, statistiques et récupération fonctionnent
  sans Internet. Seuls l'assistant IA et la sauvegarde facultative nécessitent le réseau.
- **Moteur de programmation déterministe, indépendant de l'IA.** Il est écrit en Kotlin pur (module JVM),
  donc entièrement testable. L'IA *propose*, le moteur *valide* (règles de sécurité et de progression).
- **MVVM + flux unidirectionnel.** Écran Compose sans état ← `StateFlow<UiState>` ← ViewModel ← Repository ← (Room | DataStore | API).
- **Aucun secret dans l'APK.** L'application appelle un serveur intermédiaire (proxy) qui détient la clé du fournisseur d'IA.
- **Honnêteté fonctionnelle.** Une fonctionnalité non livrée est signalée comme telle dans l'interface (`UpcomingFeatureCard`)
  au lieu d'un faux bouton.

## 2. Pile technique

| Besoin | Choix |
|---|---|
| Langage | Kotlin 2.1 (JVM 17) |
| UI | Jetpack Compose, Material 3, navigation adaptative (barre / rail) |
| Architecture | MVVM, Coroutines, Flow |
| Injection | Hilt 2.54 (KSP) |
| Préférences | DataStore Preferences |
| Base locale | Room (phase 3), migrations versionnées et testées |
| Réseau | Retrofit + OkHttp (phase 7) |
| Tâches de fond | WorkManager (rappels, synchronisation) |
| Santé | Health Connect 1.1.0 (lecture seule, avec consentement) |
| Compilation | AGP 8.9.1, compileSdk/targetSdk 36, minSdk 26, R8 pour la publication |
| Tests | JUnit 4, Robolectric (UI Compose sur JVM), Room testing |

## 3. Modules Gradle

```
FitCoachAI/
├── app/                        Application : Activity, navigation, écrans (feature/*), ViewModels
├── core/
│   ├── model/                  Kotlin pur : modèles métier partagés            [phase 1]
│   ├── designsystem/           Thème Volt & Graphite, composants Compose       [phase 1]
│   ├── datastore/              Préférences applicatives (DataStore + Hilt)    [phase 1]
│   ├── database/               Room : entités, DAO, migrations, schémas        [phase 2+]
│   ├── data/                   Repositories, chiffrement, effacement           [phase 2+]
│   ├── engine/                 Moteur de programmation, Kotlin pur, testé      [phase 4 ✔]
│   ├── ai/                     Client du serveur intermédiaire, outils, consentement [phase 7]
│   └── health/                 Intégration Health Connect                     [phase 8]
├── server/                     Proxy IA minimal (clé côté serveur)             [phase 7]
└── docs/
```

Règles de dépendance : `app → core:*` ; `core:engine` et `core:model` ne dépendent d'aucune bibliothèque Android.

## 4. Arborescence de `app` (phase 1)

```
app/src/main/java/com/fitcoach/ai/
├── FitCoachApplication.kt      @HiltAndroidApp
├── MainActivity.kt             Edge-to-edge, thème selon préférences, barres système synchronisées
├── MainViewModel.kt            Charge les préférences avant le premier rendu
├── navigation/
│   ├── Destinations.kt         12 routes + 5 destinations principales
│   └── FitCoachNavHost.kt      Graphe de navigation, règles de navigation inter-écrans
├── ui/
│   ├── FitCoachApp.kt          NavigationSuiteScaffold : barre (téléphone) / rail (tablette, paysage)
│   └── FitCoachScreen.kt       Gabarit commun : barre supérieure, retour, largeur max 720 dp
└── feature/
    ├── home/  program/  calendar/  workout/  library/  history/
    └── stats/ coach/    recovery/  nutrition/ profile/  settings/
```

## 5. Écrans et navigation

Barre inférieure (rail sur grand écran) : **Accueil · Programme · Exercices · Coach IA · Profil**.

| Écran | Accès | Phase de contenu |
|---|---|---|
| 1. Accueil / tableau de bord | barre | 1 (structure), 6 (vraies statistiques) |
| 2. Mon programme | barre | **4 (fonctionnel)** |
| 3. Calendrier | Accueil, Programme | **4 (fonctionnel)** |
| 4. Entraînement en cours | Accueil, détail de séance (mode focus) | **5 (fonctionnel)** |
| 5. Bibliothèque d'exercices | barre | **3 (fonctionnel)** |
| 6. Historique | Accueil, Profil | **6 (fonctionnel)** |
| 7. Statistiques | Accueil, Profil, Historique | **6 (fonctionnel)** |
| 8. Coach IA | barre | 7 |
| 9. Récupération | Accueil, Profil | 8 |
| 10. Nutrition | Accueil, Profil | 9 |
| 11. Profil | barre | **2 (fonctionnel)** |
| 12. Paramètres | Profil, Coach | **1 (fonctionnel)** |

Les écrans secondaires masquent la barre de navigation et affichent une flèche de retour.
Depuis un écran secondaire, un lien vers un écran principal déjà présent dans la pile y revient (pas de doublon).

## 6. Données

Entités Room (schéma v5) : `UserProfile`, `FitnessGoal`, `Exercise`, `WorkoutPlan`, `WorkoutSession`,
`ExerciseSet`, `WorkoutSchedule`, `RecoveryLog`, `BodyMeasurement`, `PersonalRecord`, `UserPreferences`,
`HydrationLog`.

```
user_profile 1──n fitness_goal                (CASCADE)
workout_plan 1──n workout_schedule            (CASCADE)
workout_schedule 1──n workout_session         (SET NULL : l'historique survit au programme)
workout_session 1──n exercise_set             (CASCADE)
exercise 1──n exercise_set                    (RESTRICT : un exercice utilisé n'est jamais supprimé)
exercise 1──n personal_record                 (CASCADE, unique par exercice et type)
recovery_log                                  (unique par jour, notes et symptômes chiffrés)
hydration_log                                 (unique par jour)
body_measurement                              (pesées ; met à jour le poids du profil)
```
Schémas exportés en JSON (`room.schemaLocation`) et migrations testées avec `MigrationTestHelper`
pour éviter toute perte de données lors des mises à jour.

## 7. Confidentialité (Loi 25 du Québec, LPRPDE)

- Données stockées localement ; sauvegarde Android automatique **désactivée** (`allowBackup=false`,
  `data_extraction_rules.xml`).
- Données de santé sensibles chiffrées par champ (AES-GCM, clé dans l'Android Keystore) : limitations, notes et
  symptômes de récupération, questionnaire nutrition, jeton du coach IA.
- Consentement explicite, granulaire et révocable pour l'IA et Health Connect.
- Exportation (JSON) et suppression complète des données depuis Paramètres (base, réglages, clé de chiffrement,
  autorisations Health Connect). Politique : [`CONFIDENTIALITE.md`](CONFIDENTIALITE.md).
- Envoi à l'IA : uniquement les champs consentis, minimisés, sans identifiant direct (le prénom n'est jamais envoyé).

## 8. Assistant IA (phase 7)

```
Téléphone (AssistantSession)            Serveur intermédiaire (server/)          Anthropic
 messages + résultats d'outils  ──────▶  jeton vérifié, consigne fixe,  ──────▶  Claude (Messages API)
 (selon consentements)          ◀──────  outils stricts, limite de débit ◀──────
 outils exécutés localement :
  get_profile / get_program / get_training_history / get_progress / search_exercises (lecture)
  propose_* → carte « Appliquer / Refuser » → PlanRepository (revérifie matériel et limitations)
```
- La boucle d'outils tourne sur le téléphone : le serveur ne conserve rien et ne voit que ce qui est autorisé.
- Le contenu brut des réponses (blocs de réflexion compris) est renvoyé tel quel au tour suivant.
- Jeton d'accès chiffré (Android Keystore) dans DataStore ; HTTPS imposé par `network_security_config`.
