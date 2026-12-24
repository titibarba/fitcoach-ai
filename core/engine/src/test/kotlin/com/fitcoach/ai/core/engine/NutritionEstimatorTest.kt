package com.fitcoach.ai.core.engine

import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import com.fitcoach.ai.core.model.SessionDuration
import com.fitcoach.ai.core.model.Sex
import com.fitcoach.ai.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class NutritionEstimatorTest {
    private fun profile(
        age: Int = 34, height: Int = 178, weight: Double = 75.0, sex: Sex = Sex.MALE,
        goals: List<FitnessGoalType> = listOf(FitnessGoalType.GENERAL_FITNESS), duration: SessionDuration = SessionDuration.MIN_45,
    ): UserProfile = ProfileDraft(
        ageText = "$age", heightText = "$height", weightText = "$weight", sex = sex, goals = goals,
        availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        sessionsPerWeekOverride = 3, sessionDuration = duration,
    ).toProfile(0L)

    @Test
    fun maintien_mifflin_st_jeor() {
        val g = NutritionEstimator.estimate(profile(), NutritionScreening())
        assertTrue(g.numbersAvailable)
        assertEquals(1700, g.restingKcal) // 10×75 + 6,25×178 − 5×34 + 5 = 1697,5
        assertEquals(2350..2600, g.energyKcal) // × 1,45 (135 min/sem), ± 5 %
        assertEquals(EnergyStrategy.MAINTENANCE, g.strategy)
        assertEquals(75..105, g.proteinGrams) // 1,0 à 1,4 g/kg
        assertEquals(2300..2600, g.waterMl)
    }

    @Test
    fun perte_de_gras_deficit_modere_jamais_sous_le_plancher() {
        val g = NutritionEstimator.estimate(profile(age = 40, height = 165, weight = 70.0, sex = Sex.FEMALE,
            goals = listOf(FitnessGoalType.FAT_LOSS), duration = SessionDuration.MIN_30), NutritionScreening())
        assertEquals(EnergyStrategy.MODERATE_DEFICIT, g.strategy)
        assertEquals(1600..1800, g.energyKcal)
        assertEquals(100..140, g.proteinGrams)
        // Petite personne peu active : le plancher (dépense au repos / 1200 kcal) s'applique.
        val small = NutritionEstimator.estimate(profile(age = 60, height = 150, weight = 52.0, sex = Sex.FEMALE,
            goals = listOf(FitnessGoalType.FAT_LOSS), duration = SessionDuration.MIN_15), NutritionScreening())
        assertTrue(small.energyKcal!!.first >= 1200)
        assertTrue(small.energyKcal!!.first >= small.restingKcal!! - 25)
    }

    @Test
    fun imc_bas_aucune_restriction() {
        val g = NutritionEstimator.estimate(profile(height = 180, weight = 58.0, goals = listOf(FitnessGoalType.FAT_LOSS)), NutritionScreening())
        assertEquals(EnergyStrategy.MAINTENANCE, g.strategy)
        assertTrue(g.warnings.any { it.contains("aucune restriction") })
    }

    @Test
    fun questionnaire_de_securite_aucun_chiffre() {
        listOf(
            NutritionScreening(eatingDisorder = true),
            NutritionScreening(pregnantOrBreastfeeding = true),
            NutritionScreening(medicalCondition = true),
        ).forEach { s ->
            val g = NutritionEstimator.estimate(profile(), s)
            assertFalse(g.numbersAvailable)
            assertNull(g.energyKcal)
            assertNull(g.proteinGrams)
            assertTrue(g.warnings.single().contains("nutritionniste"))
        }
        assertFalse(NutritionEstimator.estimate(profile(age = 16), NutritionScreening()).numbersAvailable)
    }

    @Test
    fun proteines_plafonnees_si_imc_eleve_et_prise_de_muscle_en_surplus() {
        val g = NutritionEstimator.estimate(profile(height = 170, weight = 110.0, goals = listOf(FitnessGoalType.MUSCLE_GAIN)), NutritionScreening())
        assertEquals(EnergyStrategy.SLIGHT_SURPLUS, g.strategy)
        // Poids de référence : IMC 30 × 1,70² ≈ 86,7 kg → 1,6 à 2,0 g/kg ≈ 140 à 175 g (et non 176 à 220 g).
        assertEquals(140..175, g.proteinGrams)
        val recomposition = NutritionEstimator.estimate(profile(goals = listOf(FitnessGoalType.FAT_LOSS, FitnessGoalType.MUSCLE_GAIN)), NutritionScreening())
        assertEquals(EnergyStrategy.RECOMPOSITION, recomposition.strategy)
    }

    @Test
    fun alerte_si_variation_de_poids_trop_rapide() {
        assertNull(NutritionEstimator.weightTrendWarning(listOf(0L to 80.0, 10L to 76.0))) // moins de 2 semaines
        assertTrue(NutritionEstimator.weightTrendWarning(listOf(0L to 80.0, 14L to 77.5))!!.contains("rapide"))
        assertNull(NutritionEstimator.weightTrendWarning(listOf(0L to 80.0, 28L to 78.5)))
    }
}
