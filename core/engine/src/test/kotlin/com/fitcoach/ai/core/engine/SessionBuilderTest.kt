package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.BodyArea
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.MovementPattern
import com.fitcoach.ai.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionBuilderTest {

    private val catalog = TestCatalog.exercises
    private val durations = listOf(15, 20, 30, 45, 60)

    private val profiles = listOf(
        profile(level = FitnessLevel.BEGINNER),
        profile(level = FitnessLevel.INTERMEDIATE, equipment = setOf(Equipment.DUMBBELLS, Equipment.RESISTANCE_BANDS)),
        profile(level = FitnessLevel.ADVANCED, equipment = Equipment.entries.toSet(), goals = listOf(FitnessGoalType.STRENGTH)),
        profile(level = FitnessLevel.INTERMEDIATE, areas = setOf(BodyArea.KNEE, BodyArea.WRIST)),
        profile(level = FitnessLevel.INTERMEDIATE, age = 67, equipment = setOf(Equipment.STATIONARY_BIKE)),
    )

    private fun allSessions(): List<Triple<UserProfile, Int, SessionPrescription>> =
        profiles.flatMap { p -> durations.flatMap { m -> SessionFocus.entries.map { f -> Triple(p, m, SessionBuilder(catalog, p).build(f, m)) } } }

    @Test
    fun `la seance tient dans le temps disponible`() {
        allSessions().forEach { (_, minutes, s) ->
            assertTrue("${s.focus} ${minutes}min estimé ${s.estimatedMinutes}", s.estimatedMinutes <= minutes + 1)
        }
    }

    @Test
    fun `la seance utilise raisonnablement le temps disponible`() {
        allSessions().filter { it.second >= 30 }.forEach { (_, minutes, s) ->
            assertTrue("${s.focus} ${minutes}min estimé ${s.estimatedMinutes}", s.estimatedMinutes >= minutes * 0.6)
        }
    }

    @Test
    fun `toujours un corps de seance et pas de doublon`() {
        allSessions().forEach { (_, m, s) ->
            assertTrue("${s.focus} $m", s.block(SessionBlock.MAIN).isNotEmpty())
            assertEquals(s.exercises.size, s.exercises.map { it.exerciseId }.toSet().size)
        }
    }

    @Test
    fun `seance de musculation structuree echauffement corps retour au calme`() {
        val s = SessionBuilder(catalog, profiles[1]).build(SessionFocus.FULL_BODY, 45)
        assertEquals(SessionBlock.WARM_UP, s.exercises.first().block)
        assertEquals(SessionBlock.COOL_DOWN, s.exercises.last().block)
        assertTrue(s.block(SessionBlock.MAIN).size >= 4)
    }

    @Test
    fun `materiel limitations et niveau toujours respectes`() {
        allSessions().forEach { (p, _, s) ->
            s.exercises.forEach { pe ->
                val e = TestCatalog.byId(pe.exerciseId)
                assertTrue("${e.id} matériel", e.isDoableWith(p.equipment))
                assertTrue("${e.id} zone", e.conflictsWith(p.limitations).isEmpty())
                if (p.fitnessLevel != FitnessLevel.ADVANCED) assertTrue("${e.id} difficulté", e.difficulty <= 2)
            }
        }
    }

    @Test
    fun `pas de sauts pour debutant ni apres 60 ans`() {
        allSessions().filter { (p, _, _) -> p.fitnessLevel == FitnessLevel.BEGINNER || p.age >= 60 }.forEach { (_, _, s) ->
            s.exercises.forEach { assertNotEquals(it.exerciseId, MovementPattern.PLYOMETRIC, TestCatalog.byId(it.exerciseId).pattern) }
            if (s.focus == SessionFocus.CARDIO_INTERVALS) assertNotEquals(Intensity.HIGH, s.intensity)
        }
    }

    @Test
    fun `genou signale aucun exercice sollicitant le genou`() {
        val p = profiles[3]
        SessionFocus.entries.forEach { f ->
            SessionBuilder(catalog, p).build(f, 45).exercises.forEach {
                assertTrue(it.exerciseId, BodyArea.KNEE !in TestCatalog.byId(it.exerciseId).stressedAreas)
            }
        }
    }

    @Test
    fun `objectif force avec barre series lourdes`() {
        val s = SessionBuilder(catalog, profiles[2]).build(SessionFocus.LOWER_BODY, 60)
        val loaded = s.block(SessionBlock.MAIN).filter { TestCatalog.byId(it.exerciseId).equipment.isNotEmpty() && it.repsMin != null }
        assertTrue(loaded.isNotEmpty())
        assertTrue(loaded.any { it.repsMin == 4 && it.repsMax == 6 && it.restSec >= 120 })
    }

    @Test
    fun `semaine allegee moins de series`() {
        val b = SessionBuilder(catalog, profiles[1])
        val build = b.build(SessionFocus.FULL_BODY, 45, phase = WeekPhase.BUILD)
        val deload = b.build(SessionFocus.FULL_BODY, 45, phase = WeekPhase.DELOAD)
        assertTrue(deload.isDeload)
        assertTrue(deload.block(SessionBlock.MAIN).sumOf { it.sets } < build.block(SessionBlock.MAIN).sumOf { it.sets })
        assertTrue(deload.block(SessionBlock.MAIN).all { (it.targetRpe ?: 0) <= 6 })
    }

    @Test
    fun `cardio velo prefere quand on possede un velo stationnaire`() {
        val s = SessionBuilder(catalog, profiles[4]).build(SessionFocus.CARDIO_ENDURANCE, 30)
        assertEquals("stationary_bike_endurance", s.block(SessionBlock.MAIN).single().exerciseId)
    }

    @Test
    fun `seance identique pour une meme graine`() {
        val b = SessionBuilder(catalog, profiles[1])
        assertEquals(b.build(SessionFocus.UPPER_BODY, 45, seed = 2), b.build(SessionFocus.UPPER_BODY, 45, seed = 2))
    }
}
