package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.ExerciseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TrainingStatsTest {

    private val today = LocalDate.of(2026, 12, 9) // mercredi

    private fun strength(order: Int, id: String, reps: Int, kg: Double, pain: Boolean = false) =
        LoggedSet(order, id, 1, reps, kg, null, 7, completed = true, skipped = false, painReported = pain)

    private fun cardio(sec: Int) = LoggedSet(0, "easy_run", 1, null, null, sec, 5, completed = true, skipped = false)

    private val sessions = listOf(
        CompletedSession(1, today, "A", 2400, 7, listOf(strength(0, "squat", 8, 100.0), strength(0, "squat", 8, 100.0))),
        CompletedSession(2, today.minusDays(2), "B", 1800, 5, listOf(cardio(1500))),
        CompletedSession(3, today.minusDays(9), "C", 3000, 8, listOf(strength(0, "squat", 8, 95.0))),
        CompletedSession(4, today.minusDays(40), "D", 1200, null, listOf(strength(0, "squat", 5, 90.0))),
        CompletedSession(5, today.minusDays(200), "E", 600, null, emptyList()),
    )
    private val category = { id: String -> if (id == "easy_run") ExerciseCategory.CARDIO else ExerciseCategory.STRENGTH }
    private val stats = TrainingStats(sessions, category)

    @Test
    fun `resume sur 7 jours`() {
        val s = stats.summary(StatsPeriod.WEEK, today)
        assertEquals(2, s.sessions)
        assertEquals(70, s.activeMinutes)
        assertEquals(1600.0, s.volumeKg, 0.0)
        assertEquals(25, s.cardioMinutes)
        assertEquals(6.0, s.averageEffort!!, 0.0)
        assertNull(s.adherencePercent)
    }

    @Test
    fun `periodes 30 90 et 365 jours`() {
        assertEquals(3, stats.summary(StatsPeriod.MONTH, today).sessions)
        assertEquals(4, stats.summary(StatsPeriod.QUARTER, today).sessions)
        assertEquals(5, stats.summary(StatsPeriod.YEAR, today).sessions)
    }

    @Test
    fun `series completes avec periodes vides`() {
        val daily = stats.sessionCount(StatsPeriod.WEEK, today)
        assertEquals(7, daily.size)
        assertEquals(today, daily.last().start)
        assertEquals(1.0, daily.last().value, 0.0)
        assertEquals(2.0, daily.sumOf { it.value }, 0.0)

        val weekly = stats.activeMinutes(StatsPeriod.MONTH, today)
        assertTrue(weekly.all { it.start.dayOfWeek == java.time.DayOfWeek.MONDAY })
        assertEquals(stats.summary(StatsPeriod.MONTH, today).activeMinutes.toDouble(), weekly.sumOf { it.value }, 1.0)

        val monthly = stats.monthlyRegularity(today)
        assertTrue(monthly.all { it.start.dayOfMonth == 1 })
        assertEquals(5.0, monthly.sumOf { it.value }, 0.0)
    }

    @Test
    fun `progression de la force et des charges en ordre chronologique`() {
        val strength = stats.strengthProgress("squat", StatsPeriod.QUARTER, today).points
        assertEquals(listOf(today.minusDays(40), today.minusDays(9), today), strength.map { it.start })
        assertEquals(126.6, strength.last().value, 0.05) // 100 × (1 + 8/30)
        val load = stats.loadProgress("squat", StatsPeriod.QUARTER, today).points
        assertEquals(listOf(90.0, 95.0, 100.0), load.map { it.value })
        assertEquals(listOf("squat"), stats.loadedExercises(StatsPeriod.QUARTER, today))
    }

    @Test
    fun `les series douloureuses sont exclues de la progression`() {
        val s = TrainingStats(listOf(CompletedSession(9, today, "X", 600, null, listOf(strength(0, "squat", 8, 150.0, pain = true)))), category)
        assertTrue(s.loadProgress("squat", StatsPeriod.WEEK, today).points.isEmpty())
    }

    @Test
    fun `regularite par rapport aux seances prevues`() {
        val planned = listOf(
            PlannedEntry(today.minusDays(6), done = true, skipped = false),
            PlannedEntry(today.minusDays(4), done = false, skipped = true),
            PlannedEntry(today.minusDays(2), done = true, skipped = false),
            PlannedEntry(today.minusDays(1), done = false, skipped = false), // manquée
            PlannedEntry(today.plusDays(2), done = false, skipped = false), // à venir : ignorée
        )
        assertEquals(50, TrainingStats(sessions, category, planned).summary(StatsPeriod.WEEK, today).adherencePercent)
    }

    @Test
    fun `serie de semaines actives`() {
        assertEquals(2, stats.activeWeekStreak(today))
        // Semaine en cours sans séance : la série n'est pas cassée.
        assertEquals(2, stats.activeWeekStreak(today.plusDays(5)))
        assertEquals(0, TrainingStats(emptyList(), category).activeWeekStreak(today))
    }
}
