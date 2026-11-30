package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.Equipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessTest {

    @Test
    fun `symptome inhabituel arret et consultation`() {
        val a = ReadinessAssessor.assess(DailyCheckIn(energy = 5, symptoms = setOf(WarningSymptom.CHEST_PAIN)))
        assertEquals(Readiness.STOP, a.readiness)
        assertTrue(a.messages.any { it.contains("professionnel") })
        assertTrue(a.messages.any { it.contains("911") })
    }

    @Test
    fun `niveaux de forme`() {
        assertEquals(Readiness.GOOD, ReadinessAssessor.assess(DailyCheckIn(4, 2, 2, 4, 4)).readiness)
        assertEquals(Readiness.GOOD, ReadinessAssessor.assess(DailyCheckIn()).readiness)
        assertEquals(Readiness.MODERATE, ReadinessAssessor.assess(DailyCheckIn(sleepQuality = 2, fatigue = 4)).readiness)
        assertEquals(Readiness.POOR, ReadinessAssessor.assess(DailyCheckIn(sleepQuality = 1, fatigue = 5, energy = 1)).readiness)
    }

    private val p = profile(equipment = setOf(Equipment.DUMBBELLS))
    private val adapter = SessionAdapter(TestCatalog.exercises, p)
    private val session = SessionBuilder(TestCatalog.exercises, p).build(SessionFocus.FULL_BODY, 45)

    @Test
    fun `fatigue moderee moins de series`() {
        val a = adapter.adaptForReadiness(session, Readiness.MODERATE)!!
        assertTrue(a.block(SessionBlock.MAIN).sumOf { it.sets } < session.block(SessionBlock.MAIN).sumOf { it.sets })
    }

    @Test
    fun `fatigue importante recuperation active et symptomes pas de seance`() {
        assertEquals(SessionFocus.MOBILITY, adapter.adaptForReadiness(session, Readiness.POOR)!!.focus)
        assertNull(adapter.adaptForReadiness(session, Readiness.STOP))
    }

    @Test
    fun `je n ai que 20 minutes`() {
        val short = adapter.adaptDuration(session, 20)
        assertEquals(SessionFocus.FULL_BODY, short.focus)
        assertTrue(short.estimatedMinutes <= 21)
        assertTrue(short.block(SessionBlock.MAIN).size >= 2)
    }
}
