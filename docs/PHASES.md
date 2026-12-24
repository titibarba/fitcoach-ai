# Suivi des phases

| Phase | Contenu | État |
|---|---|---|
| 1 | Projet, architecture, navigation, interface | ✅ Terminée |
| 2 | Profil utilisateur et configuration initiale | ✅ Terminée |
| 3 | Base de données Room et bibliothèque d'exercices (150+) | ✅ Terminée |
| 4 | Moteur de programmation, planification, calendrier | ✅ Terminée |
| 5 | Séance en cours, chronomètre, minuteur, reprise après fermeture | ✅ Terminée |
| 6 | Historique et statistiques (graphiques) | ✅ Terminée |
| 7 | Assistant IA (texte + voix) et serveur intermédiaire | ✅ Terminée (testée avec un faux serveur) |
| 8 | Récupération et Health Connect | ✅ Terminée (Health Connect testé avec une source simulée) |
| 9 | Nutrition | ✅ Terminée |
| 10 | Tests complets, signature, APK/AAB de publication | ✅ Terminée (APK signé non lancé sur un vrai téléphone) |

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

## Phase 10 — livré et vérifié

- Outils de compilation à jour : compileSdk et targetSdk 36, AGP 8.9.1, Robolectric 4.15.1,
  **Health Connect 1.1.0 stable** (remplace la bêta).
- **Signature de publication** hors dépôt : `scripts/create-keystore.sh`, `keystore.properties` ou variables
  d'environnement ; APK et AAB signés (signature vérifiée avec `apksigner` et `jarsigner`). Version 1.0.0.
- **Correction** : « Supprimer toutes mes données » pouvait être interrompu en quittant l'écran Réglages (l'effacement
  de la base ramène à la configuration initiale) ; l'effacement est maintenant non interruptible, retire aussi les
  autorisations Health Connect et couvre les données de nutrition. Test ajouté.
- Documentation : `docs/PUBLICATION.md` (signature, passage à la version signée, liste avant Google Play) et
  `docs/CONFIDENTIALITE.md` (politique de confidentialité, Loi 25 — coordonnées du responsable à compléter).
- Vérification complète : tous les tests (Android et serveur), lint sans erreur, APK de développement, APK et AAB de
  publication.

## Vérifications manuelles restantes (impossibles dans l'environnement de développement)

Aucun émulateur ni téléphone n'est disponible ici : l'application est testée par Robolectric (JVM) et la version de
publication est seulement compilée (R8) et signée. À faire sur un vrai téléphone :
- [ ] lancer l'APK **signé** (version minifiée par R8) et parcourir les écrans principaux ;
- [ ] Health Connect : autoriser, importer, révoquer ;
- [ ] coach IA avec votre serveur déployé et une vraie clé d'API ;
- [ ] dictée et lecture vocale en français ;
- [ ] rappels (notifications) et reprise d'une séance après fermeture de l'application.

## Phase 9 — livré et vérifié

- **Module facultatif, désactivé par défaut**, avec avertissement permanent : repères généraux, ni plan
  alimentaire ni avis médical.
- **Questionnaire de sécurité** avant tout chiffre (grossesse ou allaitement, trouble alimentaire présent ou passé,
  condition médicale touchant l'alimentation) : une réponse positive → **aucun chiffre**, orientation vers une ou un
  nutritionniste (Ordre des diététistes-nutritionnistes du Québec) ou un médecin. Réponses chiffrées ; effacées à la
  désactivation. Aucun chiffre non plus avant 18 ans.
- **Repères quotidiens** (fourchettes, calcul expliqué dans l'application) : dépense au repos (Mifflin-St Jeor),
  activité selon le volume d'entraînement prévu, énergie selon les objectifs (maintien, déficit modéré de 10 à 20 %
  plafonné — jamais sous la dépense au repos ni sous 1200/1500 kcal —, léger surplus, recomposition), protéines
  1,0 à 2,0 g/kg (poids de référence plafonné si IMC > 30, au moins 1,2 g/kg après 65 ans), eau 30 à 35 ml/kg
  + 500 ml par heure d'entraînement. IMC bas : aucune restriction. Mises en garde (IMC élevé, 70 ans et plus).
- **Hydratation** : ajout rapide (+250 / +500 / −250 ml), progression vers le repère, graphique sur 14 jours.
- **Poids** : pesée du jour (virgule acceptée), mise à jour du profil, courbe sur 6 mois, alerte si la variation
  dépasse 1 % par semaine.
- Repères du Guide alimentaire canadien. Suppression des données de nutrition ; export JSON (hydratation incluse).
- Base de données v5 (journal d'hydratation), migration automatique testée.
- Tests : moteur (6), dépôt (3), migration, parcours dans l'application (3), captures.

## Limites connues de la phase 9

- Pas de journal des repas ni de comptage des calories (choix volontaire : limiter les risques liés au suivi
  alimentaire détaillé ; possible plus tard avec précautions).
- L'assistant IA n'a pas accès aux données de nutrition (il donne seulement des repères généraux).

## Phase 8 — livré et vérifié

- **Ressenti du jour** : sommeil, fatigue, courbatures, énergie, motivation (1 à 5), symptômes d'alerte
  (douleur thoracique, malaise, essoufflement inhabituel, palpitations, douleur aiguë, fièvre) et remarques.
  Remarques et symptômes chiffrés (Android Keystore). Base de données v4, migration automatique testée.
- **Health Connect (facultatif)** : consentement explicite, puis autorisations en **lecture seule** de la FC au repos
  et du sommeil (30 derniers jours). Aucune écriture, aucun envoi hors de l'appareil. Écran de politique exigé par
  Health Connect. « Déconnecter » retire les autorisations et supprime les mesures importées (le ressenti est conservé).
  Proposition d'installation si Health Connect est absent ; message clair si l'appareil ne le prend pas en charge.
- **Analyse prudente** (jamais un diagnostic) : FC au repos comparée à votre moyenne personnelle (médiane sur
  28 jours, au moins 5 mesures), nuit courte, fatigue persistante (3 jours de fatigue importante ou 5 jours sur 7
  en baisse → réduire l'entraînement et consulter). Une mesure ne peut que rendre la recommandation plus prudente ;
  seul un symptôme d'alerte mène à l'arrêt (avec rappel du 911).
- **Effet sur l'entraînement** : bouton pour alléger, remplacer par une récupération active ou annuler la séance du
  jour ; la **recommandation de charge** tient compte de la forme du jour (jamais d'augmentation si elle est douteuse).
- Accueil : invitation à indiquer sa forme avant la séance du jour, puis rappel de la recommandation.
- Tendances sur 30 jours : forme, sommeil, FC au repos, fatigue ressentie.
- Assistant IA : nouvel outil de lecture de la récupération, avec **consentement distinct** (désactivé par défaut) ;
  les remarques libres ne sont jamais envoyées.
- Tests : moteur (8), dépôt et synchronisation (3), migration v4, progression selon la forme, assistant,
  parcours dans l'application (7), captures.

## Limites connues de la phase 8

- **Health Connect n'a pas été testé sur un vrai téléphone** : les tests utilisent une source simulée (Health Connect
  n'existe pas dans l'environnement de test). Le calcul par jour à partir des mesures brutes est, lui, testé.
- Bibliothèque Health Connect en version 1.1.0-beta01 : la version stable exige compileSdk 36 (mise à niveau prévue
  en phase 10).
- Lecture à l'ouverture de l'écran Récupération seulement (pas de lecture en arrière-plan, qui demanderait une
  autorisation supplémentaire).

## Phase 7 — livré et vérifié

- **Serveur intermédiaire** (`server/`, Cloudflare Workers, TypeScript) : seul détenteur de la clé d'API Anthropic
  (secret), appelle Claude (`claude-opus-5-5`, Messages API) avec une consigne système fixe et des outils stricts ;
  l'application ne peut ni changer la consigne, ni le modèle, ni ajouter d'outils. Jetons d'accès de l'application
  (comparaison à temps constant), limite de débit, taille de requête bornée, erreurs sans détail interne,
  `/v1/ping` pour tester le jeton sans appeler Claude. 18 tests (Vitest), vérification de types.
- **Aucune clé secrète dans l'application** : elle ne connaît que l'adresse du serveur et un jeton d'accès,
  chiffré par Android Keystore. HTTPS obligatoire (HTTP seulement vers un serveur local en version de développement).
- **Consentements** distincts, désactivés par défaut et révocables : utilisation de l'assistant, profil,
  limitations physiques (santé, consentement séparé exigeant le profil), programme, historique et progression.
  Retirer un consentement efface la conversation en cours.
- **Accès aux données honnête** : les outils sont exécutés sur le téléphone ; une donnée non autorisée renvoie
  « not_shared » et la consigne interdit à l'assistant de prétendre l'avoir analysée.
- **Modifications confirmées** : l'assistant propose (séance raccourcie à 15–60 min, adaptation à la fatigue,
  remplacement d'exercice, déplacement, programme de la semaine prochaine) ; une carte « Appliquer / Refuser »
  s'affiche et rien n'est modifié sans accord. L'application revérifie chaque modification (matériel, limitations,
  séance déjà faite) et peut la refuser même si l'utilisateur a confirmé.
- **Écran Coach IA** : conversation, suggestions des demandes du cahier des charges, activité des outils
  (« Consultation de votre programme »), erreurs claires (jeton refusé, réseau, trop de demandes), effacement.
- **Voix** : dictée en français (fr-CA) par la reconnaissance vocale de l'appareil — le texte dicté est placé dans
  le champ pour relecture avant envoi ; lecture vocale des réponses (synthèse de l'appareil), activable.
- La conversation reste en mémoire uniquement ; elle est effacée avec « Supprimer toutes mes données ».
- Tests : session de conversation contre un faux serveur (10 tests : jeton, blocs de réflexion renvoyés tels quels,
  consentements, limitations jamais envoyées sans accord, proposition confirmée / refusée / refusée par
  l'application, erreurs, refus, non-configuration), parcours dans l'application (3 tests), captures d'écran.

## Limites connues de la phase 7

- **Non testé avec le vrai service Claude** : tous les tests utilisent un faux serveur. Le premier essai réel
  se fera après le déploiement de votre serveur (voir `server/README.md`) ; la qualité des réponses n'est
  donc pas encore vérifiée.
- Pas de réponses en flux continu (la réponse s'affiche d'un bloc).
- La dictée dépend de la reconnaissance vocale installée sur l'appareil (Google, Samsung…), qui peut
  envoyer l'audio à son propre service.
- La conversation n'est pas conservée après la fermeture de l'application (choix de confidentialité).

## Phase 6 — livré et vérifié

- **Historique** : journal des séances regroupé par mois (date, durée, séries, volume, effort, commentaire,
  séances abandonnées signalées) et détail de chaque séance (séries, charges, durées, effort, douleur signalée).
- **Statistiques** sur 7 jours, 30 jours, 90 jours et 1 an : séances, minutes actives, volume soulevé,
  taux de séances prévues réalisées, effort moyen.
- **Graphiques interactifs** (toucher une barre ou un point affiche sa valeur ; description lisible par TalkBack) :
  durée d'entraînement, nombre de séances, volume, minutes de cardio, progression de la force (1RM estimé),
  évolution des charges par exercice, régularité mensuelle sur 12 mois, semaines actives consécutives.
- Records personnels listés ; compteurs réels sur l'accueil (séances et minutes de la semaine, semaines actives).
- Statistiques calculées uniquement à partir des données enregistrées ; séances abandonnées et séries douloureuses
  exclues des progressions.
- **GitHub** : dépôt `titibarba/fitcoach-ai`, intégration continue (tests, lint, APK, release R8, AAB) à chaque envoi,
  APK téléchargeable dans l'onglet Actions.
- Corrigés : interblocage possible lors de la vérification du catalogue (verrou désormais en arrière-plan),
  accessibilité des cartes de statistiques (lues comme un tout), accords au pluriel ; tests rendus robustes
  aux machines lentes (CI) et au mode paysage.

## Limites connues de la phase 6

- Pas de suppression ni de modification d'une séance passée depuis l'historique.
- Graphiques volontairement simples (pas de zoom).

## Phase 5 — livré et vérifié

- **Écran d'entraînement** (mode focus, grands boutons, écran maintenu allumé) : exercice, illustration des
  muscles, instructions, série en cours, objectif, charge conseillée et explication, exercice suivant.
- Valider une série (répétitions ou durée, charge, effort ressenti, technique incertaine), passer un exercice,
  le remplacer (variantes et exercices du même schéma compatibles avec le matériel et les limitations),
  signaler une douleur (arrêter, variante plus facile ou continuer prudemment), mettre en pause, terminer, abandonner.
- **Chronomètre** de séance (pauses exclues) et **minuteur de récupération** (+30 s, passer le repos).
- **Reprise après fermeture accidentelle** : tout l'état est enregistré en base à chaque action ; la position
  est déduite des séries enregistrées et les chronomètres des horodatages. Carte « Reprendre la séance » sur l'accueil.
- **Moteur de progression branché** sur l'historique réel : charge et répétitions préremplies d'après la
  dernière séance ; aucune augmentation après une douleur, même si l'exercice a été passé.
- Fin de séance : effort global (1–10), commentaire, résumé (durée, séries, volume, records battus),
  séance marquée « réalisée » dans le calendrier, records personnels (charge max, 1RM estimé, répétitions, durée).
- Base v3 (migration automatique testée) : état de la séance en cours, signalements par série.
- Corrigés grâce aux tests : fenêtre de fin de séance bloquante (remplacée par un panneau intégré),
  ordre ambigu de l'historique pour des séances simultanées, conseil « charge » affiché pour le poids du corps.
- Tests rendus indépendants du jour d'exécution. Total : 188 tests.

## Limites connues de la phase 5

- Pas de saisie de distance pour le cardio (la durée est enregistrée).
- Pas de son ni de vibration à la fin du repos (prévu avec les réglages de notifications).
- Pas de séance libre hors programme : on démarre une séance planifiée.

## Phase 4 — livré et vérifié

**Moteur de programmation** (`core:engine`, Kotlin pur, sans Android ni IA, 45 tests) :
- Répartition musculation / cardio / mobilité selon les objectifs pondérés par priorité et les préférences.
- Types de séances : corps entier (1 à 3 séances de musculation), haut/bas du corps (4 et plus), endurance,
  intervalles (1 par semaine maximum, 2 pour un niveau avancé), mobilité dédiée si l'objectif le justifie.
- Choix des jours parmi les disponibilités en évitant les jours consécutifs et en séparant les séances
  sollicitant les mêmes muscles ; marge de récupération toujours préservée.
- Séances de 15 à 60 minutes construites dans le temps imparti : échauffement, exercices choisis par schéma
  de mouvement, retour au calme ciblé sur les muscles travaillés.
- Sécurité : matériel disponible, exclusion des exercices sollicitant une zone signalée, pas de sauts ni
  d'intervalles intenses pour les débutants et, par prudence, à partir de 60 ans (sauf niveau avancé).
- Séries, répétitions et repos selon l'objectif (force 4–6, hypertrophie 8–12, endurance 12–15) et le niveau.
- Bloc de 4 semaines : 3 semaines de construction (mêmes exercices pour mesurer la progression) + 1 semaine allégée.
- Progression double (répétitions puis charge, +2,5 % haut du corps / +5 % bas du corps, arrondi au matériel),
  réduction après deux échecs, variante plus difficile au poids du corps, cardio +10 % maximum par semaine.
  **Aucune augmentation** en cas de douleur, de doute technique, de fatigue ou d'effort maximal.
- Forme du jour : fatigue modérée → séance allégée ; fatigue importante → récupération active ; symptôme
  inhabituel → pas d'entraînement, conseil de consulter (911 en cas d'urgence).

**Dans l'application** :
- Programme généré automatiquement à la fin de l'assistant (ou depuis l'écran Programme).
- Écran Programme : semaine du bloc, répartition, jours, prochaine séance, séances de la semaine,
  avertissement si le profil a changé ou si le bloc est terminé, régénération.
- Calendrier hebdomadaire : séances, jours de repos, navigation entre les semaines.
- Détail de séance : blocs, doses, effort visé, accès à chaque exercice ; « Je n'ai pas le temps prévu »,
  « Je suis fatigué », déplacer (jamais dans le passé ni sur un jour déjà pris), sauter / rétablir.
- Rappels de séance (WorkManager) à l'heure choisie, uniquement les jours de séance ; permission de
  notification demandée seulement à l'activation.
- Bugs trouvés par les tests et corrigés : génération annulée à la fin de l'assistant, message de confirmation
  hors de vue après une action.
- Tests : 160 tests au total.

## Limites connues de la phase 4

- La progression des charges est calculée par le moteur mais ne sera appliquée qu'avec l'enregistrement des
  séances (phase 5) ; les premières charges sont choisies par l'utilisateur.
- Déplacement par sélection de date (pas de glisser-déposer).
- La forme du jour est saisie depuis la séance ; le journal de récupération complet arrive en phase 8.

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
