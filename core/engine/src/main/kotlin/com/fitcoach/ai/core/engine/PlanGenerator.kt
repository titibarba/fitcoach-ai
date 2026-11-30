package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Exercise
import com.fitcoach.ai.core.model.UserProfile
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class PlannedSession(val date: LocalDate, val prescription: SessionPrescription)

data class GeneratedPlan(
    val name: String,
    val startDate: LocalDate,
    val weeks: Int,
    val sessions: List<PlannedSession>,
    val parameters: PlanParameters,
)

/** Paramètres retenus, enregistrés avec le programme pour expliquer et tracer la génération. */
@Serializable
data class PlanParameters(
    val engineVersion: Int,
    val strengthShare: Double,
    val cardioShare: Double,
    val mobilityShare: Double,
    val weeklyFocus: List<SessionFocus>,
    val trainingDays: List<String>,
    val sessionMinutes: Int,
    val deloadWeek: Int,
)

/**
 * Génère un bloc de [weeks] semaines : les premières de construction, la dernière allégée.
 * Les mêmes exercices sont conservés tout le bloc pour que la progression soit mesurable.
 */
class PlanGenerator(private val catalog: List<Exercise>) {

    fun generate(profile: UserProfile, startDate: LocalDate, weeks: Int = DEFAULT_WEEKS): GeneratedPlan {
        require(weeks in 1..12)
        val mix = WeeklyStructure.mix(profile)
        val focuses = WeeklyStructure.allocate(profile, mix)
        val schedule = WeeklyStructure.schedule(profile.availableDays, focuses)
        val builder = SessionBuilder(catalog, profile)
        val weekStart = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val deloadWeek = if (weeks >= 4) weeks else 0

        // Une variante d'exercices par séance de la semaine (seed), identique chaque semaine du bloc.
        val orderedDays = schedule.keys.sorted()
        val templates = orderedDays.mapIndexed { index, day ->
            day to { phase: WeekPhase -> builder.build(schedule.getValue(day), profile.sessionDuration.minutes, seed = index, phase = phase) }
        }

        val sessions = (0 until weeks).flatMap { w ->
            val phase = if (w + 1 == deloadWeek) WeekPhase.DELOAD else WeekPhase.BUILD
            templates.mapNotNull { (day, make) ->
                val date = weekStart.plusWeeks(w.toLong()).with(TemporalAdjusters.nextOrSame(day))
                // On ne planifie jamais dans le passé.
                if (date.isBefore(startDate)) null else PlannedSession(date, make(phase))
            }
        }
        return GeneratedPlan(
            name = "Programme ${weeks} semaines",
            startDate = startDate,
            weeks = weeks,
            sessions = sessions,
            parameters = PlanParameters(
                engineVersion = ENGINE_VERSION,
                strengthShare = mix.strength, cardioShare = mix.cardio, mobilityShare = mix.mobility,
                weeklyFocus = orderedDays.map { schedule.getValue(it) },
                trainingDays = orderedDays.map { it.name },
                sessionMinutes = profile.sessionDuration.minutes,
                deloadWeek = deloadWeek,
            ),
        )
    }

    companion object {
        const val DEFAULT_WEEKS = 4
        const val ENGINE_VERSION = 1
    }
}
