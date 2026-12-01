package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.engine.ProgressionAction.HOLD
import com.fitcoach.ai.core.engine.ProgressionAction.INCREASE_LOAD
import com.fitcoach.ai.core.engine.ProgressionAction.INCREASE_REPS
import com.fitcoach.ai.core.engine.ProgressionAction.REDUCE_LOAD
import com.fitcoach.ai.core.engine.ProgressionAction.SUGGEST_EASIER_VARIANT
import com.fitcoach.ai.core.engine.ProgressionAction.SUGGEST_HARDER_VARIANT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {

    private val dbPress = TestCatalog.byId("db_shoulder_press")   // haut du corps, haltères
    private val squat = TestCatalog.byId("bb_back_squat")         // bas du corps, barre
    private val pushUp = TestCatalog.byId("push_up")              // poids du corps

    private fun sets(reps: Int, w: Double?, rpe: Int?, n: Int = 3) = List(n) { SetResult(reps, w, rpe) }

    @Test
    fun `3x10 facile sur une plage 8-10 augmente la charge`() {
        val d = ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 7))
        assertEquals(INCREASE_LOAD, d.action)
        assertEquals(13.0, d.nextWeightKg!!, 0.0)
        assertEquals(8, d.nextRepsTarget)
    }

    @Test
    fun `bas du corps a la barre augmente d environ 5 pour cent arrondi a 2,5 kg`() {
        val d = ProgressionEngine.decide(squat, 5, 8, sets(8, 100.0, 8))
        assertEquals(INCREASE_LOAD, d.action)
        assertEquals(105.0, d.nextWeightKg!!, 0.0)
    }

    @Test
    fun `augmentation minimale d un cran de materiel`() {
        assertEquals(41.0, ProgressionEngine.increase(40.0, dbPress) , 0.0) // 2,5 % de 40 = 41
        assertEquals(22.5, ProgressionEngine.increase(20.0, squat), 0.0)
    }

    @Test
    fun `dans la plage on vise une repetition de plus a charge egale`() {
        val d = ProgressionEngine.decide(dbPress, 8, 12, listOf(SetResult(10, 12.0, 7), SetResult(9, 12.0, 8), SetResult(9, 12.0, 8)))
        assertEquals(INCREASE_REPS, d.action)
        assertEquals(12.0, d.nextWeightKg!!, 0.0)
        assertEquals(10, d.nextRepsTarget)
    }

    @Test
    fun `effort maximal on n augmente pas`() {
        val d = ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 10))
        assertEquals(HOLD, d.action)
        assertEquals(12.0, d.nextWeightKg!!, 0.0)
    }

    @Test
    fun `douleur jamais d augmentation et variante simplifiee`() {
        val d = ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 6), SessionFlags(painReported = true))
        assertEquals(SUGGEST_EASIER_VARIANT, d.action)
        assertTrue(d.nextWeightKg!! < 12.0)
        assertTrue(d.reason.contains("professionnel"))
    }

    @Test
    fun `doute technique on maintient`() {
        val d = ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 6), SessionFlags(techniqueDoubt = true))
        assertEquals(HOLD, d.action)
    }

    @Test
    fun `recuperation insuffisante on reduit et fatigue moderee on maintient`() {
        assertEquals(REDUCE_LOAD, ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 6), readiness = Readiness.POOR).action)
        assertEquals(HOLD, ProgressionEngine.decide(dbPress, 8, 10, sets(10, 12.0, 6), readiness = Readiness.MODERATE).action)
    }

    @Test
    fun `aucune regle n augmente en presence d un signal de doute`() {
        val risky = listOf(
            SessionFlags(painReported = true) to Readiness.GOOD,
            SessionFlags(techniqueDoubt = true) to Readiness.GOOD,
            SessionFlags() to Readiness.MODERATE,
            SessionFlags() to Readiness.POOR,
            SessionFlags() to Readiness.STOP,
        )
        risky.forEach { (f, r) ->
            val d = ProgressionEngine.decide(dbPress, 8, 10, sets(12, 12.0, 5), f, r)
            assertNotEquals("$f $r", INCREASE_LOAD, d.action)
            assertTrue("$f $r", (d.nextWeightKg ?: 0.0) <= 12.0)
        }
    }

    @Test
    fun `objectif manque une fois on maintient deux fois on reduit`() {
        val missed = listOf(SetResult(8, 20.0, 9), SetResult(6, 20.0, 10), SetResult(5, 20.0, 10))
        assertEquals(HOLD, ProgressionEngine.decide(dbPress, 8, 10, missed, consecutiveMisses = 0).action)
        val d = ProgressionEngine.decide(dbPress, 8, 10, missed, consecutiveMisses = 1)
        assertEquals(REDUCE_LOAD, d.action)
        assertEquals(18.0, d.nextWeightKg!!, 0.0)
    }

    @Test
    fun `poids du corps maitrise variante plus difficile`() {
        val d = ProgressionEngine.decide(pushUp, 8, 15, sets(15, null, 7))
        assertEquals(SUGGEST_HARDER_VARIANT, d.action)
    }

    @Test
    fun `premiere seance sans historique`() {
        assertEquals(HOLD, ProgressionEngine.decide(dbPress, 8, 10, emptyList()).action)
        assertTrue(ProgressionEngine.decide(dbPress, 8, 10, emptyList()).reason.contains("charge"))
        // Au poids du corps, on ne parle pas de charge.
        assertTrue(!ProgressionEngine.decide(pushUp, 8, 15, emptyList()).reason.contains("charge"))
    }

    @Test
    fun `cardio plus 10 pour cent maximum et seulement si facile`() {
        assertEquals(33, ProgressionEngine.nextCardioMinutes(30, true, 5, Readiness.GOOD))
        assertEquals(30, ProgressionEngine.nextCardioMinutes(30, true, 8, Readiness.GOOD))
        assertEquals(30, ProgressionEngine.nextCardioMinutes(30, false, 5, Readiness.GOOD))
        assertEquals(21, ProgressionEngine.nextCardioMinutes(30, true, 5, Readiness.POOR))
        assertEquals(0, ProgressionEngine.nextCardioMinutes(30, true, 5, Readiness.STOP))
    }
}
