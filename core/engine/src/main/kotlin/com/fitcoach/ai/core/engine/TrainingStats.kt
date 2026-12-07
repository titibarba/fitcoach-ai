package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.ExerciseCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Séance réalisée, telle qu'utilisée par les statistiques. */
data class CompletedSession(
    val id: Long,
    val date: LocalDate,
    val title: String,
    val activeSec: Int,
    val perceivedEffort: Int?,
    val sets: List<LoggedSet>,
)

/** Séance planifiée : sert au taux de régularité (réalisées / prévues). */
data class PlannedEntry(val date: LocalDate, val done: Boolean, val skipped: Boolean)

enum class StatsPeriod(val days: Long) { WEEK(7), MONTH(30), QUARTER(90), YEAR(365) }

enum class Bucket { DAY, WEEK, MONTH }

data class ChartPoint(val start: LocalDate, val value: Double)

data class StatsSummary(
    val sessions: Int,
    val activeMinutes: Int,
    val volumeKg: Double,
    val cardioMinutes: Int,
    /** Séances réalisées / séances prévues échues, en % ; null s'il n'y avait rien de prévu. */
    val adherencePercent: Int?,
    val averageEffort: Double?,
)

data class ExerciseProgress(val exerciseId: String, val points: List<ChartPoint>)

/**
 * Statistiques calculées à partir des seules données réelles enregistrées (aucune estimation inventée).
 * Pur Kotlin, entièrement testé.
 */
class TrainingStats(
    private val sessions: List<CompletedSession>,
    private val categoryOf: (String) -> ExerciseCategory?,
    private val planned: List<PlannedEntry> = emptyList(),
) {

    fun bucketFor(period: StatsPeriod) = when (period) {
        StatsPeriod.WEEK -> Bucket.DAY
        StatsPeriod.MONTH, StatsPeriod.QUARTER -> Bucket.WEEK
        StatsPeriod.YEAR -> Bucket.MONTH
    }

    private fun startOf(period: StatsPeriod, today: LocalDate) = today.minusDays(period.days - 1)

    private fun inPeriod(period: StatsPeriod, today: LocalDate) =
        sessions.filter { !it.date.isBefore(startOf(period, today)) && !it.date.isAfter(today) }

    fun summary(period: StatsPeriod, today: LocalDate): StatsSummary {
        val s = inPeriod(period, today)
        val dueStart = startOf(period, today)
        val due = planned.filter { !it.date.isBefore(dueStart) && !it.date.isAfter(today) && (it.done || it.skipped || it.date.isBefore(today)) }
        val efforts = s.mapNotNull { it.perceivedEffort }
        return StatsSummary(
            sessions = s.size,
            activeMinutes = s.sumOf { it.activeSec } / 60,
            volumeKg = s.sumOf { WorkoutProgress.volumeKg(it.sets) },
            cardioMinutes = s.sumOf { cardioSeconds(it) } / 60,
            adherencePercent = if (due.isEmpty()) null else (due.count { it.done } * 100 / due.size),
            averageEffort = if (efforts.isEmpty()) null else efforts.average(),
        )
    }

    private fun cardioSeconds(s: CompletedSession) =
        s.sets.filter { it.completed && !it.skipped && categoryOf(it.exerciseId) == ExerciseCategory.CARDIO }.sumOf { it.durationSec ?: 0 }

    fun bucketStart(date: LocalDate, bucket: Bucket): LocalDate = when (bucket) {
        Bucket.DAY -> date
        Bucket.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        Bucket.MONTH -> date.withDayOfMonth(1)
    }

    private fun next(date: LocalDate, bucket: Bucket) = when (bucket) {
        Bucket.DAY -> date.plusDays(1)
        Bucket.WEEK -> date.plusWeeks(1)
        Bucket.MONTH -> date.plusMonths(1)
    }

    /** Série complète (y compris les périodes vides à 0) pour un graphique en barres. */
    private fun series(period: StatsPeriod, today: LocalDate, value: (List<CompletedSession>) -> Double): List<ChartPoint> {
        val bucket = bucketFor(period)
        val byBucket = inPeriod(period, today).groupBy { bucketStart(it.date, bucket) }
        val points = mutableListOf<ChartPoint>()
        var cursor = bucketStart(startOf(period, today), bucket)
        while (!cursor.isAfter(today)) {
            points += ChartPoint(cursor, value(byBucket[cursor].orEmpty()))
            cursor = next(cursor, bucket)
        }
        return points
    }

    fun sessionCount(period: StatsPeriod, today: LocalDate) = series(period, today) { it.size.toDouble() }
    fun activeMinutes(period: StatsPeriod, today: LocalDate) = series(period, today) { l -> l.sumOf { it.activeSec } / 60.0 }
    fun volume(period: StatsPeriod, today: LocalDate) = series(period, today) { l -> l.sumOf { WorkoutProgress.volumeKg(it.sets) } }
    fun cardioMinutes(period: StatsPeriod, today: LocalDate) = series(period, today) { l -> l.sumOf { cardioSeconds(it) } / 60.0 }

    /** Régularité mensuelle sur l'année : séances réalisées par mois. */
    fun monthlyRegularity(today: LocalDate) = series(StatsPeriod.YEAR, today) { it.size.toDouble() }

    /** Exercices ayant des charges enregistrées sur la période, du plus pratiqué au moins pratiqué. */
    fun loadedExercises(period: StatsPeriod, today: LocalDate): List<String> =
        inPeriod(period, today).flatMap { s -> s.sets.filter { it.completed && !it.skipped && (it.weightKg ?: 0.0) > 0 }.map { it.exerciseId } }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    /** Progression de la force : 1RM estimé (Epley) le plus élevé de chaque séance, séries douloureuses exclues. */
    fun strengthProgress(exerciseId: String, period: StatsPeriod, today: LocalDate) =
        perSession(exerciseId, period, today) { sets ->
            sets.filter { (it.reps ?: 0) in 1..12 }.maxOfOrNull { PersonalRecords.estimatedOneRepMax(it.weightKg!!, it.reps!!) }
        }

    /** Évolution de la charge maximale utilisée à chaque séance. */
    fun loadProgress(exerciseId: String, period: StatsPeriod, today: LocalDate) =
        perSession(exerciseId, period, today) { sets -> sets.maxOfOrNull { it.weightKg!! } }

    private fun perSession(
        exerciseId: String, period: StatsPeriod, today: LocalDate, metric: (List<LoggedSet>) -> Double?,
    ): ExerciseProgress = ExerciseProgress(
        exerciseId,
        inPeriod(period, today).sortedBy { it.date }.mapNotNull { s ->
            val sets = s.sets.filter {
                it.exerciseId == exerciseId && it.completed && !it.skipped && !it.painReported && (it.weightKg ?: 0.0) > 0
            }
            metric(sets)?.let { ChartPoint(s.date, (it * 10).toLong() / 10.0) }
        },
    )

    /** Semaines consécutives (jusqu'à la semaine en cours) avec au moins une séance. */
    fun activeWeekStreak(today: LocalDate): Int {
        val weeks = sessions.map { bucketStart(it.date, Bucket.WEEK) }.toSet()
        var cursor = bucketStart(today, Bucket.WEEK)
        // La semaine en cours ne casse pas la série si elle n'a pas encore de séance.
        if (cursor !in weeks) cursor = cursor.minusWeeks(1)
        var streak = 0
        while (cursor in weeks) { streak++; cursor = cursor.minusWeeks(1) }
        return streak
    }
}
