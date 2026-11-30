package com.fitcoach.ai.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.WEDNESDAY

class ProfileDraftTest {

    private val valid = ProfileDraft(
        firstName = "Alex",
        ageText = "34", heightText = "178", weightText = "72,5",
        goals = listOf(FitnessGoalType.STRENGTH),
        availableDays = setOf(MONDAY, WEDNESDAY, FRIDAY),
    )

    @Test
    fun `brouillon valide sans erreur et converti en profil`() {
        assertTrue(valid.validateAll().isEmpty())
        val p = valid.toProfile(1_000L)
        assertEquals(34, p.age)
        assertEquals(72.5, p.weightKg, 0.0001)
        assertEquals(FitnessGoalType.STRENGTH, p.primaryGoal)
        assertEquals(1_000L, p.createdAtEpochMs)
    }

    @Test
    fun `champs corporels requis`() {
        val errors = ProfileDraft().validate(ProfileSection.BODY)
        assertEquals(
            setOf(ProfileError.AGE_REQUIRED, ProfileError.HEIGHT_REQUIRED, ProfileError.WEIGHT_REQUIRED),
            errors,
        )
    }

    @Test
    fun `bornes age taille poids`() {
        val d = valid.copy(ageText = "5", heightText = "300", weightText = "12")
        assertEquals(
            setOf(ProfileError.AGE_OUT_OF_RANGE, ProfileError.HEIGHT_OUT_OF_RANGE, ProfileError.WEIGHT_OUT_OF_RANGE),
            d.validate(ProfileSection.BODY),
        )
        assertTrue(valid.copy(ageText = "14").validate(ProfileSection.BODY).isEmpty())
        assertTrue(valid.copy(ageText = "100").validate(ProfileSection.BODY).isEmpty())
        assertEquals(setOf(ProfileError.AGE_OUT_OF_RANGE), valid.copy(ageText = "13").validate(ProfileSection.BODY))
    }

    @Test
    fun `poids accepte virgule et point`() {
        assertEquals(80.5, valid.copy(weightText = "80.5").weightKg!!, 0.0001)
        assertEquals(80.5, valid.copy(weightText = " 80,5 ").weightKg!!, 0.0001)
    }

    @Test
    fun `au moins un objectif et ordre de priorite conserve`() {
        assertEquals(setOf(ProfileError.GOAL_REQUIRED), valid.copy(goals = emptyList()).validate(ProfileSection.GOALS))
        val d = ProfileDraft().toggleGoal(FitnessGoalType.ENDURANCE).toggleGoal(FitnessGoalType.MOBILITY)
            .toggleGoal(FitnessGoalType.STRENGTH).toggleGoal(FitnessGoalType.MOBILITY)
        assertEquals(listOf(FitnessGoalType.ENDURANCE, FitnessGoalType.STRENGTH), d.goals)
    }

    @Test
    fun `au moins un jour disponible`() {
        assertEquals(setOf(ProfileError.DAY_REQUIRED), valid.copy(availableDays = emptySet()).validate(ProfileSection.AVAILABILITY))
    }

    @Test
    fun `suggestion ne remplit jamais tous les jours des 3 jours disponibles`() {
        assertEquals(1, suggestedSessionsPerWeek(1, FitnessLevel.BEGINNER))
        assertEquals(2, suggestedSessionsPerWeek(2, FitnessLevel.BEGINNER))
        assertEquals(2, suggestedSessionsPerWeek(3, FitnessLevel.ADVANCED))
        assertEquals(3, suggestedSessionsPerWeek(7, FitnessLevel.BEGINNER))
        assertEquals(4, suggestedSessionsPerWeek(7, FitnessLevel.INTERMEDIATE))
        assertEquals(5, suggestedSessionsPerWeek(7, FitnessLevel.ADVANCED))
        assertEquals(0, suggestedSessionsPerWeek(0, FitnessLevel.ADVANCED))
    }

    @Test
    fun `retirer un jour ramene le nombre de seances choisi dans les bornes`() {
        val d = valid.copy(availableDays = setOf(MONDAY, WEDNESDAY, FRIDAY, SATURDAY), sessionsPerWeekOverride = 4)
            .toggleDay(SATURDAY)
        assertEquals(3, d.sessionsPerWeek)
        assertTrue(d.validate(ProfileSection.AVAILABILITY).isEmpty())
    }

    @Test
    fun `notes de limitation limitees en longueur`() {
        val d = valid.copy(limitationNotes = "x".repeat(ProfileLimits.NOTES_MAX + 1))
        assertEquals(setOf(ProfileError.NOTES_TOO_LONG), d.validate(ProfileSection.PREFERENCES))
    }

    @Test
    fun `aller retour profil vers brouillon sans perte`() {
        val p = valid.copy(limitedAreas = setOf(BodyArea.KNEE), limitationNotes = "Genou sensible").toProfile(5L)
        val back = ProfileDraft.from(p).toProfile(9L)
        assertEquals(p.copy(updatedAtEpochMs = 9L), back)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `conversion d un brouillon invalide refusee`() {
        ProfileDraft().toProfile(0L)
    }
}
