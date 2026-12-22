import type Anthropic from "@anthropic-ai/sdk";

/**
 * Outils que l'application exécute SUR LE TÉLÉPHONE (les données ne quittent l'appareil que
 * sous forme de résultats d'outils, et seulement pour les catégories autorisées par l'utilisateur).
 * Les outils « propose_* » ne modifient rien sans la confirmation explicite de l'utilisateur.
 * Ordre et contenu stables : ils font partie du préfixe mis en cache.
 */
const empty = { type: "object", properties: {}, required: [], additionalProperties: false } as const;

export const TOOLS: Anthropic.Beta.BetaTool[] = [
  {
    name: "get_profile",
    description:
      "Profil de l'utilisateur : âge, niveau, expérience, objectifs (par priorité), disponibilités, durée des séances, " +
      "lieu, matériel, préférences, et limitations physiques si l'utilisateur les partage. " +
      "Renvoie {status: 'not_shared'} si l'utilisateur n'a pas autorisé cette catégorie.",
    strict: true,
    input_schema: empty,
  },
  {
    name: "get_program",
    description:
      "Programme actif : date du jour, semaine du bloc, et séances à venir (schedule_id, date, type, durée, statut, " +
      "exercices avec dose). Utilisez les schedule_id renvoyés pour toute proposition de modification.",
    strict: true,
    input_schema: empty,
  },
  {
    name: "get_training_history",
    description:
      "Séances réalisées sur les N dernières semaines : date, durée, effort ressenti, et pour chaque exercice les séries " +
      "(répétitions, charge, durée) avec les signalements de douleur.",
    strict: true,
    input_schema: {
      type: "object",
      properties: { weeks: { type: "integer", minimum: 1, maximum: 52, description: "Nombre de semaines (1 à 52)." } },
      required: ["weeks"],
      additionalProperties: false,
    },
  },
  {
    name: "get_recovery",
    description:
      "Journal de récupération des derniers jours : ressenti (sommeil, fatigue, courbatures, énergie, motivation, " +
      "échelles 1 à 5), symptômes d'alerte signalés, FC au repos et durée de sommeil importées de Health Connect, " +
      "et forme du jour évaluée par l'application avec ses recommandations. Indicateurs, pas un diagnostic.",
    strict: true,
    input_schema: {
      type: "object",
      properties: { days: { type: "integer", enum: [7, 14, 30] } },
      required: ["days"],
      additionalProperties: false,
    },
  },
  {
    name: "get_progress",
    description:
      "Statistiques calculées sur une période : séances, minutes, volume, régularité, minutes de cardio, " +
      "et progression des charges et du 1RM estimé par exercice. Valeurs calculées par l'application, pas des estimations.",
    strict: true,
    input_schema: {
      type: "object",
      properties: { period_days: { type: "integer", enum: [7, 30, 90, 365] } },
      required: ["period_days"],
      additionalProperties: false,
    },
  },
  {
    name: "search_exercises",
    description:
      "Cherche dans la bibliothèque les exercices COMPATIBLES avec l'utilisateur (son matériel, son niveau, ses " +
      "limitations). Filtres facultatifs ; renvoie exercise_id, nom, muscles, matériel.",
    strict: true,
    input_schema: {
      type: "object",
      properties: {
        query: { type: "string", description: "Texte libre (nom, muscle), peut être vide." },
        equipment: {
          type: "string",
          enum: ["ANY", "NONE", "DUMBBELLS", "BARBELL", "KETTLEBELL", "RESISTANCE_BANDS", "MACHINES", "PULL_UP_BAR"],
          description: "Matériel exigé (ANY = indifférent, NONE = sans matériel).",
        },
        similar_to_exercise_id: { type: "string", description: "Même schéma de mouvement que cet exercice, ou vide." },
      },
      required: ["query", "equipment", "similar_to_exercise_id"],
      additionalProperties: false,
    },
  },
  {
    name: "propose_session_duration",
    description:
      "Propose de reconstruire une séance planifiée pour une durée disponible (« je n'ai que 20 minutes »). " +
      "L'utilisateur confirme ou refuse ; le résultat indique ce qui a été fait.",
    strict: true,
    input_schema: {
      type: "object",
      properties: {
        schedule_id: { type: "integer" },
        minutes: { type: "integer", enum: [15, 20, 30, 45, 60] },
        reason: { type: "string", description: "Explication courte montrée à l'utilisateur." },
      },
      required: ["schedule_id", "minutes", "reason"],
      additionalProperties: false,
    },
  },
  {
    name: "propose_fatigue_adaptation",
    description:
      "Propose d'adapter une séance à la fatigue déclarée : 'moderate' = séance allégée, 'high' = récupération active. " +
      "Ne pas utiliser en cas de symptôme inquiétant : conseiller alors l'arrêt et un avis médical.",
    strict: true,
    input_schema: {
      type: "object",
      properties: {
        schedule_id: { type: "integer" },
        level: { type: "string", enum: ["moderate", "high"] },
        reason: { type: "string" },
      },
      required: ["schedule_id", "level", "reason"],
      additionalProperties: false,
    },
  },
  {
    name: "propose_exercise_replacement",
    description:
      "Propose de remplacer un exercice d'une séance planifiée par un autre exercice compatible (trouvé avec " +
      "search_exercises). Séries et répétitions conservées.",
    strict: true,
    input_schema: {
      type: "object",
      properties: {
        schedule_id: { type: "integer" },
        exercise_id: { type: "string", description: "Exercice à remplacer." },
        replacement_exercise_id: { type: "string" },
        reason: { type: "string" },
      },
      required: ["schedule_id", "exercise_id", "replacement_exercise_id", "reason"],
      additionalProperties: false,
    },
  },
  {
    name: "propose_move_session",
    description: "Propose de déplacer une séance planifiée à une autre date (jamais dans le passé, jamais sur un jour déjà occupé).",
    strict: true,
    input_schema: {
      type: "object",
      properties: {
        schedule_id: { type: "integer" },
        date: { type: "string", description: "Date au format AAAA-MM-JJ." },
        reason: { type: "string" },
      },
      required: ["schedule_id", "date", "reason"],
      additionalProperties: false,
    },
  },
  {
    name: "propose_next_week_program",
    description:
      "Propose de générer un nouveau bloc de programme commençant lundi prochain, à partir du profil actuel " +
      "(« prépare mon programme de la semaine prochaine »). Les séances réalisées sont conservées.",
    strict: true,
    input_schema: {
      type: "object",
      properties: { reason: { type: "string" } },
      required: ["reason"],
      additionalProperties: false,
    },
  },
];

export const TOOL_NAMES = new Set(TOOLS.map((t) => t.name));
