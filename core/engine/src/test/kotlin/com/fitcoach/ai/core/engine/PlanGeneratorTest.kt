package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PlanGeneratorTest {

    private val gen = PlanGenerator(TestCatalog.exercises)
    private val monday = LocalDate.of(2026, 11, 30)
    private val p = profile(
        goals = listOf(FitnessGoalType.MUSCLE_GAIN, FitnessGoalType.ENDURANCE),
        days = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
        equipment = setOf(Equipment.DUMBBELLS, Equipment.BENCH),
    )

    @Test
    fun `quatre semaines avec le bon nombre de seances par semaine`() {
        val plan = gen.generate(p, monday)
        assertEquals(4 * p.sessionsPerWeek, plan.sessions.size)
        plan.sessions.groupBy { it.date.minusDays((it.date.dayOfWeek.value - 1).toLong()) }.values.forEach {
            assertEquals(p.sessionsPerWeek, it.size)
        }
    }

    @Test
    fun `ne remplit pas toutes les journees disponibles`() {
        val plan = gen.generate(p, monday)
        assertTrue(p.sessionsPerWeek < p.availableDays.size)
        val week1 = plan.sessions.filter { it.date.isBefore(monday.plusDays(7)) }
        assertTrue(week1.size < p.availableDays.size)
    }

    @Test
    fun `seances uniquement sur les jours disponibles et jamais dans le passe`() {
        val wednesday = monday.plusDays(2)
        val plan = gen.generate(p, wednesday)
        plan.sessions.forEach {
            assertTrue(it.date.dayOfWeek in p.availableDays)
            assertTrue(!it.date.isBefore(wednesday))
        }
    }

    @Test
    fun `derniere semaine allegee et memes exercices pendant le bloc`() {
        val plan = gen.generate(p, monday)
        val byWeek = plan.sessions.groupBy { (it.date.toEpochDay() - monday.toEpochDay()) / 7 }
        assertTrue(byWeek.getValue(3).all { it.prescription.isDeload })
        assertTrue(byWeek.getValue(0).none { it.prescription.isDeload })
        val ids = { w: Long -> byWeek.getValue(w).map { s -> s.prescription.exercises.map { it.exerciseId } } }
        assertEquals(ids(0), ids(1))
        assertEquals(ids(1), ids(2))
        assertEquals(plan.parameters.weeklyFocus.size, p.sessionsPerWeek)
    }

    @Test
    fun `chaque seance respecte la duree choisie`() {
        gen.generate(p, monday).sessions.forEach {
            assertTrue(it.prescription.estimatedMinutes <= p.sessionDuration.minutes + 1)
            assertEquals(p.sessionDuration.minutes, it.prescription.plannedMinutes)
        }
    }
}
