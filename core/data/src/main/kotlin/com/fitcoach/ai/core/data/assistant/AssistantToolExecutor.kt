package com.fitcoach.ai.core.data.assistant

import com.fitcoach.ai.core.data.repository.ExerciseRepository
import com.fitcoach.ai.core.data.repository.GenerationResult
import com.fitcoach.ai.core.data.repository.HistoryRepository
import com.fitcoach.ai.core.data.repository.MoveResult
import com.fitcoach.ai.core.data.repository.PlanRepository
import com.fitcoach.ai.core.data.repository.ProfileRepository
import com.fitcoach.ai.core.engine.ExerciseSelector
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.StatsPeriod
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.ExerciseFilter
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/** Modification proposée par l'assistant, soumise à la confirmation de l'utilisateur. */
data class Proposal(val title: String, val details: String)

/** Résultat d'un outil : texte JSON renvoyé à Claude, et éventuellement une erreur d'outil. */
data class ToolOutcome(val json: String, val isError: Boolean = false)

/**
 * Exécute localement les outils de l'assistant. Chaque lecture vérifie le consentement de la
 * catégorie ; sans consentement, l'outil répond « not_shared » et ne lit rien.
 */
class AssistantToolExecutor @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val planRepository: PlanRepository,
    private val historyRepository: HistoryRepository,
    private val exerciseRepository: ExerciseRepository,
    private val clock: Clock,
    private val recoveryRepository: com.fitcoach.ai.core.data.repository.RecoveryRepository,
) {
    private fun today() = LocalDate.now(clock)

    private fun notShared(category: String) = ToolOutcome(buildJsonObject {
        put("status", "not_shared")
        put("category", category)
        put("message", "L'utilisateur n'a pas autorisé l'assistant à consulter cette catégorie de données.")
    }.toString())

    private fun error(message: String) = ToolOutcome(buildJsonObject { put("status", "error"); put("message", message) }.toString(), isError = true)

    /** Libellés affichés dans la conversation pendant l'exécution (transparence). */
    fun activityLabel(name: String): String = when (name) {
        "get_profile" -> "Consultation de votre profil"
        "get_program" -> "Consultation de votre programme"
        "get_training_history" -> "Consultation de votre historique"
        "get_progress" -> "Calcul de vos statistiques"
        "get_recovery" -> "Consultation de votre récupération"
        "search_exercises" -> "Recherche dans la bibliothèque"
        else -> "Préparation d'une proposition"
    }

    private fun frenchDate(d: LocalDate): String =
        d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.CANADA_FRENCH))

    fun isProposal(name: String) = name.startsWith("propose_")

    /** Décrit la proposition pour la carte de confirmation ; null si l'outil n'est pas une proposition valide. */
    suspend fun describeProposal(name: String, input: JsonObject, config: AssistantConfig): Proposal? {
        if (!config.shareProgram) return null
        val reason = input.str("reason")
        val session = input.long("schedule_id")?.let { planRepository.session(it).first() }
        val sessionLabel = session?.let { "« ${it.prescription.title} » du ${frenchDate(it.date)}" } ?: "séance"
        return when (name) {
            "propose_session_duration" -> Proposal("Adapter la séance à ${input.int("minutes")} min", "$sessionLabel. $reason")
            "propose_fatigue_adaptation" -> Proposal(
                if (input.str("level") == "high") "Remplacer par une récupération active" else "Alléger la séance",
                "$sessionLabel. $reason",
            )
            "propose_exercise_replacement" -> {
                val from = exerciseRepository.exercise(input.str("exercise_id")).first()?.nameFr ?: input.str("exercise_id")
                val to = exerciseRepository.exercise(input.str("replacement_exercise_id")).first()?.nameFr ?: input.str("replacement_exercise_id")
                Proposal("Remplacer $from par $to", "$sessionLabel. $reason")
            }
            "propose_move_session" -> Proposal("Déplacer la séance au ${runCatching { frenchDate(LocalDate.parse(input.str("date"))) }.getOrElse { input.str("date") }}", "$sessionLabel. $reason")
            "propose_next_week_program" -> Proposal("Générer le programme à partir de lundi prochain", reason)
            else -> null
        }
    }

    /** Lecture (aucun effet). */
    suspend fun read(name: String, input: JsonObject, config: AssistantConfig): ToolOutcome = when (name) {
        "get_profile" -> if (!config.shareProfile) notShared("profile") else profile(config)
        "get_program" -> if (!config.shareProgram) notShared("program") else program()
        "get_training_history" -> if (!config.shareHistory) notShared("history") else history((input.int("weeks") ?: 4).coerceIn(1, 52))
        "get_progress" -> if (!config.shareHistory) notShared("history") else progress(input.int("period_days") ?: 30)
        "get_recovery" -> if (!config.shareRecovery) notShared("recovery") else recovery(input.int("days") ?: 7)
        "search_exercises" -> searchExercises(input, config)
        else -> error("Outil inconnu : $name")
    }

    /** Application d'une proposition confirmée par l'utilisateur. */
    suspend fun apply(name: String, input: JsonObject): ToolOutcome {
        val id = input.long("schedule_id")
        fun applied(message: String) = ToolOutcome(buildJsonObject { put("status", "applied"); put("message", message) }.toString())
        fun failed(message: String) = ToolOutcome(buildJsonObject { put("status", "not_applied"); put("message", message) }.toString())
        return when (name) {
            "propose_session_duration" -> {
                val minutes = input.int("minutes") ?: return error("minutes manquant")
                if (id == null || planRepository.session(id).first() == null) return failed("Séance introuvable.")
                planRepository.adaptDuration(id, minutes); applied("Séance reconstruite pour $minutes minutes.")
            }
            "propose_fatigue_adaptation" -> {
                if (id == null || planRepository.session(id).first() == null) return failed("Séance introuvable.")
                val level = if (input.str("level") == "high") Readiness.POOR else Readiness.MODERATE
                planRepository.adaptForReadiness(id, level)
                applied(if (level == Readiness.POOR) "Séance remplacée par une récupération active." else "Séance allégée.")
            }
            "propose_exercise_replacement" -> {
                if (id == null) return failed("Séance introuvable.")
                if (planRepository.replaceExercise(id, input.str("exercise_id"), input.str("replacement_exercise_id"))) applied("Exercice remplacé.")
                else failed("Remplacement impossible (exercice absent de la séance, déjà présent, ou incompatible avec le matériel ou les limitations).")
            }
            "propose_move_session" -> {
                val date = runCatching { LocalDate.parse(input.str("date")) }.getOrNull() ?: return failed("Date invalide.")
                if (id == null) return failed("Séance introuvable.")
                when (planRepository.moveSession(id, date)) {
                    MoveResult.MOVED -> applied("Séance déplacée au $date.")
                    MoveResult.DAY_TAKEN -> failed("Une séance est déjà prévue ce jour-là.")
                    MoveResult.IN_THE_PAST -> failed("Impossible de déplacer dans le passé.")
                    MoveResult.NOT_MOVABLE -> failed("Séance déjà réalisée.")
                    MoveResult.NOT_FOUND -> failed("Séance introuvable.")
                }
            }
            "propose_next_week_program" -> {
                val monday = today().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                when (planRepository.generatePlan(monday)) {
                    is GenerationResult.Generated -> applied("Nouveau programme généré à partir du $monday.")
                    GenerationResult.NoProfile -> failed("Profil absent.")
                }
            }
            else -> error("Outil inconnu : $name")
        }
    }

    private suspend fun profile(config: AssistantConfig): ToolOutcome {
        val p = profileRepository.profile.first() ?: return ToolOutcome("""{"status":"empty"}""")
        return ToolOutcome(buildJsonObject {
            put("age", p.age)
            put("height_cm", p.heightCm)
            put("weight_kg", p.weightKg)
            put("fitness_level", p.fitnessLevel.name)
            put("experience", p.experience.name)
            putJsonArray("goals_by_priority") { p.goals.forEach { add(JsonPrimitive(it.name)) } }
            putJsonArray("available_days") { p.availableDays.sorted().forEach { add(JsonPrimitive(it.name)) } }
            put("sessions_per_week", p.sessionsPerWeek)
            put("session_minutes", p.sessionDuration.minutes)
            put("location", p.location.name)
            putJsonArray("equipment") { p.equipment.forEach { add(JsonPrimitive(it.name)) } }
            putJsonArray("activities") { p.activities.forEach { add(JsonPrimitive(it.name)) } }
            putJsonArray("preferred_types") { p.preferredTypes.forEach { add(JsonPrimitive(it.name)) } }
            if (config.shareLimitations) {
                putJsonArray("limited_areas") { p.limitations.areas.forEach { add(JsonPrimitive(it.name)) } }
                put("limitation_notes", p.limitations.notes)
            } else {
                put("limitations", "not_shared")
            }
        }.toString())
    }

    /** Récupération : ressenti, symptômes et mesures. Les remarques libres ne sont jamais envoyées. */
    private suspend fun recovery(days: Int): ToolOutcome {
        val o = recoveryRepository.overview.first()
        val from = o.today.minusDays(days.coerceIn(1, 30).toLong() - 1)
        val entries = o.days.filter { !it.date.isBefore(from) }
        if (entries.isEmpty()) return ToolOutcome(buildJsonObject {
            put("status", "empty"); put("message", "Aucun ressenti ni aucune mesure sur cette période.")
        }.toString())
        return ToolOutcome(buildJsonObject {
            put("today", o.today.toString())
            put("scales", "1 = faible, 5 = élevé (fatigue et courbatures : 5 = très fatigué / très courbaturé)")
            put("today_readiness", o.report.readiness?.name ?: "unknown")
            put("today_recommendations", kotlinx.serialization.json.JsonArray(o.report.messages.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            o.report.restingHrBaseline?.let { put("resting_hr_baseline_bpm", it) }
            put("days", kotlinx.serialization.json.buildJsonArray {
                entries.forEach { d ->
                    add(buildJsonObject {
                        put("date", d.date.toString())
                        d.checkIn?.let { c ->
                            c.sleepQuality?.let { put("sleep_quality", it) }
                            c.fatigue?.let { put("fatigue", it) }
                            c.soreness?.let { put("soreness", it) }
                            c.energy?.let { put("energy", it) }
                            c.motivation?.let { put("motivation", it) }
                            if (c.symptoms.isNotEmpty()) put("warning_symptoms", c.symptoms.joinToString(",") { it.name })
                        }
                        d.restingHeartRate?.let { put("resting_hr_bpm", it) }
                        d.sleepMinutes?.let { put("sleep_minutes", it) }
                    })
                }
            })
        }.toString())
    }

    private suspend fun program(): ToolOutcome {
        val plan = planRepository.activePlan.first() ?: return ToolOutcome(buildJsonObject {
            put("status", "empty"); put("today", today().toString()); put("message", "Aucun programme actif.")
        }.toString())
        val upcoming = plan.sessions.filter { !it.date.isBefore(today()) }.sortedBy { it.date }.take(14)
        return ToolOutcome(buildJsonObject {
            put("today", today().toString())
            put("today_weekday", today().dayOfWeek.name)
            put("block_week", plan.weekOf(today()) ?: 0)
            put("block_weeks", plan.weeks)
            put("block_end", plan.endDate.toString())
            putJsonArray("upcoming_sessions") {
                upcoming.forEach { s ->
                    add(buildJsonObject {
                        put("schedule_id", s.id)
                        put("date", s.date.toString())
                        put("title", s.prescription.title)
                        put("focus", s.prescription.focus.name)
                        put("planned_minutes", s.prescription.plannedMinutes)
                        put("status", s.status.name)
                        put("deload_week", s.prescription.isDeload)
                        putJsonArray("exercises") {
                            s.prescription.exercises.forEach { e ->
                                add(buildJsonObject {
                                    put("exercise_id", e.exerciseId); put("name", e.nameFr); put("block", e.block.name)
                                    put("sets", e.sets)
                                    e.repsMin?.let { put("reps", "$it-${e.repsMax}") }
                                    e.durationSec?.let { put("duration_sec", it) }
                                    put("rest_sec", e.restSec)
                                })
                            }
                        }
                    })
                }
            }
        }.toString())
    }

    private suspend fun history(weeks: Int): ToolOutcome {
        val since = today().minusWeeks(weeks.toLong())
        val names = exerciseRepository.exercises.first().associate { it.id to it.nameFr }
        val entries = historyRepository.history.first().filter { !it.date.isBefore(since) }
        if (entries.isEmpty()) return ToolOutcome(buildJsonObject { put("status", "empty"); put("weeks", weeks) }.toString())
        return ToolOutcome(buildJsonObject {
            put("weeks", weeks)
            putJsonArray("sessions") {
                entries.forEach { e ->
                    add(buildJsonObject {
                        put("date", e.date.toString()); put("title", e.title); put("active_minutes", e.activeSec / 60)
                        e.perceivedEffort?.let { put("effort_1_10", it) }
                        put("abandoned", e.abandoned)
                        putJsonArray("exercises") {
                            e.sets.groupBy { it.exerciseOrder }.toSortedMap().values.forEach { sets ->
                                add(buildJsonObject {
                                    val id = sets.first().exerciseId
                                    put("exercise_id", id); put("name", names[id] ?: id)
                                    put("sets", JsonArray(sets.map { s ->
                                        buildJsonObject {
                                            if (s.skipped) put("skipped", true)
                                            s.reps?.let { put("reps", it) }; s.weightKg?.let { put("kg", it) }
                                            s.durationSec?.let { put("sec", it) }; s.rpe?.let { put("rpe", it) }
                                            if (s.painReported) put("pain_reported", true)
                                        }
                                    }))
                                })
                            }
                        }
                    })
                }
            }
        }.toString())
    }

    private suspend fun progress(days: Int): ToolOutcome {
        val period = StatsPeriod.entries.firstOrNull { it.days == days.toLong() } ?: StatsPeriod.MONTH
        val stats = historyRepository.stats.first()
        val s = stats.summary(period, today())
        val names = exerciseRepository.exercises.first().associate { it.id to it.nameFr }
        return ToolOutcome(buildJsonObject {
            put("period_days", period.days)
            put("sessions", s.sessions); put("active_minutes", s.activeMinutes); put("volume_kg", s.volumeKg)
            put("cardio_minutes", s.cardioMinutes)
            s.adherencePercent?.let { put("planned_sessions_done_percent", it) }
            s.averageEffort?.let { put("average_effort", it) }
            put("active_week_streak", stats.activeWeekStreak(today()))
            putJsonArray("exercise_progress") {
                stats.loadedExercises(period, today()).take(6).forEach { id ->
                    add(buildJsonObject {
                        put("exercise_id", id); put("name", names[id] ?: id)
                        put("max_load_kg_by_session", JsonArray(stats.loadProgress(id, period, today()).points.map {
                            buildJsonObject { put("date", it.start.toString()); put("kg", it.value) }
                        }))
                        put("estimated_1rm_kg_by_session", JsonArray(stats.strengthProgress(id, period, today()).points.map {
                            buildJsonObject { put("date", it.start.toString()); put("kg", it.value) }
                        }))
                    })
                }
            }
        }.toString())
    }

    private suspend fun searchExercises(input: JsonObject, config: AssistantConfig): ToolOutcome {
        val catalog = exerciseRepository.exercises.first()
        val profile = if (config.shareProfile) profileRepository.profile.first() else null
        // Filtrage de compatibilité (matériel, niveau, limitations) uniquement si le profil est partagé.
        val pool = profile?.let { ExerciseSelector(catalog, it).allowed } ?: catalog
        val reference = input.str("similar_to_exercise_id").takeIf { it.isNotBlank() }?.let { id -> catalog.firstOrNull { it.id == id } }
        val equipment = input.str("equipment")
        val results = pool.asSequence()
            .filter { ExerciseFilter(query = input.str("query")).matches(it, emptySet()) }
            .filter { reference == null || (it.pattern == reference.pattern && it.id != reference.id) }
            .filter {
                when (equipment) {
                    "", "ANY" -> true
                    "NONE" -> it.equipment.isEmpty()
                    else -> runCatching { Equipment.valueOf(equipment) }.getOrNull()?.let { e -> e in it.equipment } ?: true
                }
            }
            .take(12).toList()
        return ToolOutcome(buildJsonObject {
            put("filtered_for_user", profile != null)
            putJsonArray("exercises") {
                results.forEach { e ->
                    add(buildJsonObject {
                        put("exercise_id", e.id); put("name", e.nameFr); put("category", e.category.name)
                        put("primary_muscle", e.primaryMuscle.name); put("difficulty", e.difficulty)
                        putJsonArray("equipment") { e.equipment.forEach { add(JsonPrimitive(it.name)) } }
                    })
                }
            }
        }.toString())
    }
}

private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

