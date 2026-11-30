package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.FitnessGoalType.ENDURANCE
import com.fitcoach.ai.core.model.FitnessGoalType.GENERAL_FITNESS
import com.fitcoach.ai.core.model.FitnessGoalType.MOBILITY
import com.fitcoach.ai.core.model.FitnessGoalType.MUSCLE_GAIN
import com.fitcoach.ai.core.model.FitnessGoalType.STRENGTH
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY

class WeeklyStructureTest {

    @Test
    fun `objectif principal pese plus que les suivants`() {
        val a = WeeklyStructure.mix(profile(goals = listOf(STRENGTH, ENDURANCE)))
        val b = WeeklyStructure.mix(profile(goals = listOf(ENDURANCE, STRENGTH)))
        assertTrue(a.strength > a.cardio)
        assertTrue(b.cardio > b.strength)
        assertEquals(1.0, a.strength + a.cardio + a.mobility, 1e-9)
    }

    @Test
    fun `le nombre de seances est toujours respecte`() {
        for (n in 1..6) for (goals in FitnessGoalType.entries.map { listOf(it) } + listOf(listOf(STRENGTH, ENDURANCE, MOBILITY)))
            for (level in FitnessLevel.entries) {
                val p = profile(level = level, goals = goals, sessions = n)
                assertEquals("$n $goals $level", n, WeeklyStructure.allocate(p).size)
            }
    }

    @Test
    fun `quatre seances de musculation en haut et bas du corps`() {
        // 5 séances, masse musculaire : 4 de musculation (haut/bas) et 1 de cardio.
        val focus = WeeklyStructure.allocate(profile(goals = listOf(MUSCLE_GAIN), sessions = 5))
        assertEquals(4, focus.count { it == SessionFocus.UPPER_BODY || it == SessionFocus.LOWER_BODY })
        assertTrue(focus.count { it == SessionFocus.UPPER_BODY } >= 1)
        assertTrue(focus.count { it == SessionFocus.LOWER_BODY } >= 1)
    }

    @Test
    fun `quatre seances masse musculaire trois corps entier et un cardio`() {
        val focus = WeeklyStructure.allocate(profile(goals = listOf(MUSCLE_GAIN), sessions = 4))
        assertEquals(3, focus.count { it == SessionFocus.FULL_BODY })
        assertEquals(1, focus.count { it == SessionFocus.CARDIO_ENDURANCE })
    }

    @Test
    fun `objectif mobilite cree une seance dediee`() {
        val focus = WeeklyStructure.allocate(profile(goals = listOf(MOBILITY), sessions = 3))
        assertTrue(SessionFocus.MOBILITY in focus)
    }

    @Test
    fun `condition generale combine musculation et cardio`() {
        val focus = WeeklyStructure.allocate(profile(goals = listOf(GENERAL_FITNESS), sessions = 3))
        assertTrue(focus.any { it in setOf(SessionFocus.FULL_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY) })
        assertTrue(focus.any { it == SessionFocus.CARDIO_ENDURANCE || it == SessionFocus.CARDIO_INTERVALS })
    }

    @Test
    fun `intervalles limites`() {
        for (level in FitnessLevel.entries) for (n in 1..6) {
            val focus = WeeklyStructure.allocate(profile(level = level, goals = listOf(ENDURANCE), sessions = n))
            val intervals = focus.count { it == SessionFocus.CARDIO_INTERVALS }
            val max = if (level == FitnessLevel.ADVANCED) 2 else 1
            assertTrue("$level $n -> $focus", intervals <= max)
        }
    }

    @Test
    fun `trois seances sur sept jours jamais consecutives`() {
        val s = WeeklyStructure.schedule(DayOfWeek.entries.toSet(), List(3) { SessionFocus.FULL_BODY })
        val days = s.keys.sorted()
        assertEquals(3, days.size)
        days.zipWithNext().forEach { (a, b) -> assertTrue("$days", b.value - a.value >= 2) }
        assertFalse(MONDAY in days && SUNDAY in days)
    }

    @Test
    fun `respecte strictement les disponibilites`() {
        val avail = setOf(MONDAY, TUESDAY, THURSDAY)
        val s = WeeklyStructure.schedule(avail, List(2) { SessionFocus.FULL_BODY })
        assertTrue(avail.containsAll(s.keys))
        assertEquals(setOf(MONDAY, THURSDAY), s.keys)
    }

    @Test
    fun `pas deux seances sollicitant les memes muscles d affilee si evitable`() {
        val s = WeeklyStructure.schedule(
            setOf(MONDAY, TUESDAY, THURSDAY, FRIDAY),
            listOf(SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY, SessionFocus.UPPER_BODY, SessionFocus.LOWER_BODY),
        )
        assertTrue(s[MONDAY] != s[TUESDAY])
        assertTrue(s[THURSDAY] != s[FRIDAY])
    }

    @Test
    fun `intervalles eloignes de la seance bas du corps`() {
        val s = WeeklyStructure.schedule(
            setOf(MONDAY, TUESDAY, WEDNESDAY, SATURDAY),
            listOf(SessionFocus.LOWER_BODY, SessionFocus.CARDIO_INTERVALS, SessionFocus.UPPER_BODY, SessionFocus.CARDIO_ENDURANCE),
        )
        val lowerDay = s.entries.first { it.value == SessionFocus.LOWER_BODY }.key
        val intervalDay = s.entries.first { it.value == SessionFocus.CARDIO_INTERVALS }.key
        val gap = ((intervalDay.value - lowerDay.value) + 7) % 7
        assertTrue("$s", gap != 1 && gap != 6)
    }
}
