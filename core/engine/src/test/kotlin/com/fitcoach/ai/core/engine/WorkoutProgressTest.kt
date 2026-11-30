package com.fitcoach.ai.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutProgressTest {

    private fun pe(id: String, sets: Int) = PrescribedExercise(id, id, SessionBlock.MAIN, sets, 8, 12, restSec = 60)
    private val session = SessionPrescription(SessionFocus.FULL_BODY, "S", 30, Intensity.MODERATE,
        listOf(pe("a", 1), pe("b", 3), pe("c", 2)))

    private fun log(order: Int, n: Int, skipped: Boolean = false, id: String = "x") =
        LoggedSet(order, id, n, 10, 20.0, null, 7, completed = !skipped, skipped = skipped)

    @Test
    fun `position deduite des series enregistrees`() {
        assertEquals(WorkoutPosition(0, 1), WorkoutProgress.position(session, emptyList()))
        assertEquals(WorkoutPosition(1, 1), WorkoutProgress.position(session, listOf(log(0, 1))))
        assertEquals(WorkoutPosition(1, 3), WorkoutProgress.position(session, listOf(log(0, 1), log(1, 1), log(1, 2))))
    }

    @Test
    fun `passer un exercice compte comme series passees`() {
        val logged = listOf(log(0, 1), log(1, 1), log(1, 2, true), log(1, 3, true))
        assertEquals(WorkoutPosition(2, 1), WorkoutProgress.position(session, logged))
    }

    @Test
    fun `seance terminee`() {
        val logged = listOf(log(0, 1)) + (1..3).map { log(1, it) } + (1..2).map { log(2, it) }
        assertNull(WorkoutProgress.position(session, logged))
        assertEquals(1f, WorkoutProgress.fraction(session, logged))
    }

    @Test
    fun `chronometre exclut les pauses et repos restant`() {
        assertEquals(100, WorkoutProgress.activeSeconds(100, null, 999_999))
        assertEquals(130, WorkoutProgress.activeSeconds(100, 1_000, 31_000))
        assertEquals(45, WorkoutProgress.restRemaining(100_000, 55_000))
        assertEquals(1, WorkoutProgress.restRemaining(100_000, 99_500))
        assertEquals(0, WorkoutProgress.restRemaining(100_000, 120_000))
        assertEquals(0, WorkoutProgress.restRemaining(null, 0))
    }

    @Test
    fun `records charges repetitions et duree`() {
        val press = TestCatalog.byId("db_shoulder_press")
        val sets = listOf(
            LoggedSet(0, press.id, 1, 10, 12.0, null, 7, true, false),
            LoggedSet(0, press.id, 2, 6, 14.0, null, 9, true, false),
            LoggedSet(0, press.id, 3, 12, 16.0, null, 9, true, false, painReported = true),
        )
        val r = PersonalRecords.candidates(press, sets).associate { it.type to it.value }
        assertEquals(14.0, r[RecordType.MAX_WEIGHT]!!, 0.0)
        assertEquals(16.8, r[RecordType.ESTIMATED_1RM]!!, 0.05) // 14 × (1 + 6/30) = 16,8 (la série douloureuse est ignorée)

        val pushUp = TestCatalog.byId("push_up")
        assertEquals(listOf(RecordCandidate("push_up", RecordType.MAX_REPS, 15.0)),
            PersonalRecords.candidates(pushUp, listOf(LoggedSet(0, "push_up", 1, 15, null, null, 8, true, false))))

        val plank = TestCatalog.byId("plank")
        assertEquals(RecordType.LONGEST_DURATION,
            PersonalRecords.candidates(plank, listOf(LoggedSet(0, "plank", 1, null, null, null, 45, true, false).copy(durationSec = 45))).single().type)
        assertTrue(PersonalRecords.candidates(pushUp, listOf(log(0, 1, skipped = true, id = "push_up"))).isEmpty())
    }
}
