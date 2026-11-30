package com.fitcoach.ai.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.catalog.AssetExerciseCatalogSource
import com.fitcoach.ai.core.data.repository.GenerationResult
import com.fitcoach.ai.core.data.repository.MoveResult
import com.fitcoach.ai.core.data.repository.OfflineExerciseRepository
import com.fitcoach.ai.core.data.repository.OfflinePlanRepository
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.engine.Readiness
import com.fitcoach.ai.core.engine.SessionFocus
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.ProfileDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
class PlanRepositoryTest {

    private val today = LocalDate.of(2026, 11, 30) // lundi
    private val clock = Clock.fixed(today.atTime(9, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private lateinit var db: FitCoachDatabase
    private lateinit var profiles: OfflineProfileRepository
    private lateinit var repo: OfflinePlanRepository

    private val profile = ProfileDraft(
        ageText = "34", heightText = "178", weightText = "75",
        goals = listOf(FitnessGoalType.GENERAL_FITNESS),
        availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
    ).toProfile(1L)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        profiles = OfflineProfileRepository(db.profileDao(), AesGcmCipher({ key }))
        val exercises = OfflineExerciseRepository(db.exerciseDao(), AssetExerciseCatalogSource(ApplicationProvider.getApplicationContext()))
        repo = OfflinePlanRepository(db.trainingDao(), profiles, exercises, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun sans_profil_pas_de_programme() = runTest {
        assertEquals(GenerationResult.NoProfile, repo.generatePlan())
        assertNull(repo.activePlan.first())
    }

    @Test
    fun generation_et_lecture() = runTest {
        profiles.saveProfile(profile)
        val r = repo.generatePlan() as GenerationResult.Generated
        val plan = repo.activePlan.first()!!
        assertEquals(r.planId, plan.id)
        assertEquals(4 * profile.sessionsPerWeek, plan.sessions.size)
        assertEquals(1, plan.weekOf(today))
        assertEquals(today, plan.nextSession(today)!!.date)
        assertNotNull(plan.parameters)
        assertTrue(plan.sessions.all { it.date.dayOfWeek in profile.availableDays })
    }

    @Test
    fun regeneration_remplace_le_programme_actif() = runTest {
        profiles.saveProfile(profile)
        repo.generatePlan()
        val first = repo.activePlan.first()!!
        repo.generatePlan()
        val second = repo.activePlan.first()!!
        assertTrue(second.id != first.id)
        val leftovers = db.trainingDao().schedulesForPlan(first.id).count { it.status == "PLANNED" }
        assertEquals(0, leftovers)
    }

    @Test
    fun deplacer_une_seance() = runTest {
        profiles.saveProfile(profile)
        repo.generatePlan()
        val plan = repo.activePlan.first()!!
        val s = plan.sessions.first()
        val taken = plan.sessions[1].date
        assertEquals(MoveResult.DAY_TAKEN, repo.moveSession(s.id, taken))
        assertEquals(MoveResult.IN_THE_PAST, repo.moveSession(s.id, today.minusDays(1)))
        val free = (1..6L).map { today.plusDays(it) }.first { d -> plan.sessions.none { it.date == d } }
        assertEquals(MoveResult.MOVED, repo.moveSession(s.id, free))
        val moved = repo.session(s.id).first()!!
        assertEquals(free, moved.date)
        assertEquals(s.date, moved.movedFrom)
    }

    @Test
    fun seance_realisee_non_deplacable() = runTest {
        profiles.saveProfile(profile)
        repo.generatePlan()
        val s = repo.activePlan.first()!!.sessions.first()
        repo.setStatus(s.id, ScheduleStatus.DONE)
        assertEquals(MoveResult.NOT_MOVABLE, repo.moveSession(s.id, today.plusDays(1)))
    }

    @Test
    fun adapter_la_duree() = runTest {
        profiles.saveProfile(profile.copy(sessionDuration = com.fitcoach.ai.core.model.SessionDuration.MIN_45))
        repo.generatePlan()
        val s = repo.activePlan.first()!!.sessions.first()
        repo.adaptDuration(s.id, 20)
        val adapted = repo.session(s.id).first()!!.prescription
        assertEquals(20, adapted.plannedMinutes)
        assertTrue(adapted.estimatedMinutes <= 21)
        assertEquals(s.prescription.focus, adapted.focus)
    }

    @Test
    fun fatigue_importante_et_symptomes() = runTest {
        profiles.saveProfile(profile)
        repo.generatePlan()
        val sessions = repo.activePlan.first()!!.sessions
        assertTrue(repo.adaptForReadiness(sessions[0].id, Readiness.POOR))
        assertEquals(SessionFocus.MOBILITY, repo.session(sessions[0].id).first()!!.prescription.focus)
        assertFalse(repo.adaptForReadiness(sessions[1].id, Readiness.STOP))
        assertEquals(ScheduleStatus.SKIPPED, repo.session(sessions[1].id).first()!!.status)
    }
}
