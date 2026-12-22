package com.fitcoach.ai.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.data.catalog.AssetExerciseCatalogSource
import com.fitcoach.ai.core.data.repository.OfflineExerciseRepository
import com.fitcoach.ai.core.data.repository.OfflinePlanRepository
import com.fitcoach.ai.core.data.repository.OfflineProfileRepository
import com.fitcoach.ai.core.data.repository.OfflineWorkoutRepository
import com.fitcoach.ai.core.data.repository.ScheduleStatus
import com.fitcoach.ai.core.data.repository.SetInput
import com.fitcoach.ai.core.data.security.AesGcmCipher
import com.fitcoach.ai.core.database.FitCoachDatabase
import com.fitcoach.ai.core.engine.PrescribedExercise
import com.fitcoach.ai.core.engine.ProgressionAction
import com.fitcoach.ai.core.engine.RecordType
import com.fitcoach.ai.core.engine.SessionBlock
import com.fitcoach.ai.core.engine.WorkoutPosition
import com.fitcoach.ai.core.model.Equipment
import com.fitcoach.ai.core.model.FitnessGoalType
import com.fitcoach.ai.core.model.FitnessLevel
import com.fitcoach.ai.core.model.ProfileDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.crypto.KeyGenerator

/** Horloge pilotée par le test. */
class TestClock(var instant: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = instant
    fun advance(seconds: Long) { instant = instant.plusSeconds(seconds) }
}

@RunWith(RobolectricTestRunner::class)
class WorkoutRepositoryTest {

    private val clock = TestClock(LocalDate.of(2026, 11, 30).atTime(9, 0).toInstant(ZoneOffset.UTC))
    private lateinit var db: FitCoachDatabase
    private lateinit var plans: OfflinePlanRepository
    private lateinit var repo: OfflineWorkoutRepository
    private lateinit var history: com.fitcoach.ai.core.data.repository.OfflineHistoryRepository
    private lateinit var recovery: com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val profiles = OfflineProfileRepository(db.profileDao(), AesGcmCipher({ key }))
        val exercises = OfflineExerciseRepository(db.exerciseDao(), AssetExerciseCatalogSource(ApplicationProvider.getApplicationContext()))
        plans = OfflinePlanRepository(db.trainingDao(), profiles, exercises, clock)
        recovery = com.fitcoach.ai.core.data.repository.OfflineRecoveryRepository(db.trainingDao(), AesGcmCipher({ key }), clock)
        repo = OfflineWorkoutRepository(db.trainingDao(), plans, exercises, clock, recovery)
        history = com.fitcoach.ai.core.data.repository.OfflineHistoryRepository(db.trainingDao(), exercises, ZoneOffset.UTC)
        profiles.saveProfile(
            ProfileDraft(
                ageText = "34", heightText = "178", weightText = "75", fitnessLevel = FitnessLevel.INTERMEDIATE,
                goals = listOf(FitnessGoalType.MUSCLE_GAIN),
                availableDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                equipment = setOf(Equipment.DUMBBELLS, Equipment.BENCH),
            ).toProfile(0L),
        )
        plans.generatePlan()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun todayScheduleId() = plans.activePlan.first()!!.sessions.first { it.date == LocalDate.now(clock) }.id
    private suspend fun w() = repo.activeWorkout.first()!!

    @Test
    fun demarrer_et_reprendre_une_seule_seance() = runTest {
        val id = repo.start(todayScheduleId())
        assertEquals(id, repo.start(todayScheduleId()))
        assertEquals(WorkoutPosition(0, 1), w().position)
    }

    @Test
    fun series_repos_et_progression_dans_la_seance() = runTest {
        repo.start(todayScheduleId())
        val main = w().prescription.exercises.indexOfFirst { it.block == SessionBlock.MAIN && it.sets > 1 }
        // Échauffement et exercices avant : une série chacun, ou passer.
        while (w().position!!.exerciseIndex < main) repo.skipCurrentExercise()
        val ex = w().current!!
        repo.logSet(SetInput(reps = 10, weightKg = 12.0, rpe = 7))
        assertEquals(WorkoutPosition(main, 2), w().position)
        assertEquals(ex.restSec, w().restRemaining(clock.millis()))
        clock.advance(30)
        assertEquals(ex.restSec - 30, w().restRemaining(clock.millis()))
        repo.extendRest(30)
        assertEquals(ex.restSec, w().restRemaining(clock.millis()))
        repo.skipRest()
        assertEquals(0, w().restRemaining(clock.millis()))
    }

    @Test
    fun pause_gele_le_chronometre_et_le_repos() = runTest {
        repo.start(todayScheduleId())
        repo.skipCurrentExercise()
        repo.logSet(SetInput(reps = 10, weightKg = 10.0))
        clock.advance(100)
        val rest = w().restRemaining(clock.millis())
        val active = w().activeSeconds(clock.millis())
        repo.pause()
        clock.advance(600)
        assertTrue(w().paused)
        assertEquals(active, w().activeSeconds(clock.millis()))
        assertEquals(rest, w().restRemaining(clock.millis()))
        repo.resume()
        clock.advance(10)
        assertEquals(active + 10, w().activeSeconds(clock.millis()))
        assertEquals(maxOf(0, rest - 10), w().restRemaining(clock.millis()))
    }

    @Test
    fun remplacer_un_exercice() = runTest {
        repo.start(todayScheduleId())
        repo.skipCurrentExercise()
        val before = w().current!!
        repo.replaceCurrentExercise("band_row", "Rowing à l'élastique")
        val after = w().current!!
        assertEquals("band_row", after.exerciseId)
        assertEquals(before.sets, after.sets)
        assertTrue(after.note!!.contains(before.nameFr))
    }

    @Test
    fun terminer_marque_la_seance_realisee_et_cree_les_records() = runTest {
        val scheduleId = todayScheduleId()
        repo.start(scheduleId)
        repo.skipCurrentExercise()
        val ex = w().current!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = 10, weightKg = 20.0, rpe = 7)) }
        clock.advance(1200)
        val summary = repo.finish(perceivedEffort = 7, notes = " Bonne séance ")!!
        assertEquals(ex.sets, summary.completedSets)
        assertTrue(summary.skippedSets >= 1)
        assertEquals(ex.sets * 200.0, summary.volumeKg, 0.0)
        assertEquals(1200, summary.activeSec)
        assertTrue(summary.newRecords.isEmpty()) // première fois : pas présenté comme « record battu »
        assertNull(repo.activeWorkout.first())
        assertEquals(ScheduleStatus.DONE, plans.session(scheduleId).first()!!.status)
        assertNotNull(db.trainingDao().getRecord(ex.exerciseId, RecordType.MAX_WEIGHT.name))
    }

    @Test
    fun la_seance_suivante_recommande_une_charge_superieure_si_reussie() = runTest {
        val first = todayScheduleId()
        repo.start(first)
        repo.skipCurrentExercise()
        val ex = w().current!!
        val top = ex.repsMax!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = top, weightKg = 20.0, rpe = 7)) }
        repo.finish(7, "")

        // Prochaine séance contenant le même exercice (même type de séance, semaine suivante).
        val next = plans.activePlan.first()!!.sessions.first { s ->
            s.status == ScheduleStatus.PLANNED && s.prescription.exercises.any { it.exerciseId == ex.exerciseId }
        }
        val sessionId = repo.start(next.id)
        val decision = repo.recommendation(ex, sessionId)!!
        assertEquals(ProgressionAction.INCREASE_LOAD, decision.action)
        assertTrue(decision.nextWeightKg!! > 20.0)

        // Record battu à la séance suivante.
        val sameIndex = w().prescription.exercises.indexOfFirst { it.exerciseId == ex.exerciseId }
        while (w().position!!.exerciseIndex < sameIndex) repo.skipCurrentExercise()
        repeat(ex.sets) { repo.logSet(SetInput(reps = ex.repsMin, weightKg = decision.nextWeightKg, rpe = 8)) }
        val summary = repo.finish(8, "")!!
        assertTrue(summary.newRecords.any { it.type == RecordType.MAX_WEIGHT && it.value == decision.nextWeightKg })
    }

    @Test
    fun fatigue_du_jour_signalee_charge_reduite_au_lieu_d_augmenter() = runTest {
        val first = todayScheduleId()
        repo.start(first)
        repo.skipCurrentExercise()
        val ex = w().current!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = ex.repsMax!!, weightKg = 20.0, rpe = 7)) }
        repo.finish(7, "")
        val next = nextWith(ex.exerciseId)
        clock.instant = next.date.atTime(8, 0).toInstant(ZoneOffset.UTC)
        recovery.saveCheckIn(com.fitcoach.ai.core.engine.DailyCheckIn(sleepQuality = 1, fatigue = 5, soreness = 4, energy = 1), null)
        val d = repo.recommendation(ex, repo.start(next.id))!!
        assertEquals(ProgressionAction.REDUCE_LOAD, d.action)
        assertTrue(d.nextWeightKg!! < 20.0)
    }

    @Test
    fun douleur_signalee_pas_d_augmentation_la_fois_suivante() = runTest {
        repo.start(todayScheduleId())
        repo.skipCurrentExercise()
        val ex = w().current!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = ex.repsMax, weightKg = 20.0, rpe = 6, painReported = it == 0)) }
        repo.finish(6, "")
        val next = plans.activePlan.first()!!.sessions.first { it.status == ScheduleStatus.PLANNED }
        val d = repo.recommendation(ex, repo.start(next.id))!!
        assertEquals(ProgressionAction.SUGGEST_EASIER_VARIANT, d.action)
        assertTrue(d.nextWeightKg!! < 20.0)
    }

    @Test
    fun exercice_passe_pour_douleur_bloque_l_augmentation_malgre_une_bonne_seance_avant() = runTest {
        // Séance 1 : réussie (justifierait une augmentation).
        repo.start(todayScheduleId())
        repo.skipCurrentExercise()
        val ex = w().current!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = ex.repsMax, weightKg = 20.0, rpe = 6)) }
        repo.finish(6, "")
        clock.advance(2 * 86_400)
        // Séance 2 : exercice passé à cause d'une douleur.
        repo.start(nextWith(ex.exerciseId).id)
        val idx = w().prescription.exercises.indexOfFirst { it.exerciseId == ex.exerciseId }
        while (w().position!!.exerciseIndex < idx) repo.skipCurrentExercise()
        repo.skipCurrentExercise(painReported = true)
        repo.finish(5, "")
        clock.advance(2 * 86_400)
        // Séance 3 : aucune augmentation.
        val d = repo.recommendation(ex, repo.start(nextWith(ex.exerciseId).id))!!
        assertTrue(d.action != ProgressionAction.INCREASE_LOAD && d.action != ProgressionAction.INCREASE_REPS)
    }

    private suspend fun nextWith(exerciseId: String) = plans.activePlan.first()!!.sessions.first { s ->
        s.status == ScheduleStatus.PLANNED && s.prescription.exercises.any { it.exerciseId == exerciseId }
    }

    @Test
    fun historique_statistiques_et_records() = runTest {
        val scheduleId = todayScheduleId()
        repo.start(scheduleId)
        repo.skipCurrentExercise()
        val ex = w().current!!
        repeat(ex.sets) { repo.logSet(SetInput(reps = 10, weightKg = 20.0, rpe = 7)) }
        clock.advance(1800)
        repo.finish(7, "Bien")
        // Une séance abandonnée apparaît dans le journal mais pas dans les statistiques.
        val other = plans.activePlan.first()!!.sessions.first { it.status == ScheduleStatus.PLANNED }
        repo.start(other.id)
        repo.abandon()

        val entries = history.history.first()
        assertEquals(2, entries.size)
        val done = entries.first { !it.abandoned }
        assertEquals(LocalDate.now(clock), done.date)
        assertEquals(ex.sets, done.completedSets)
        assertEquals(ex.sets * 200.0, done.volumeKg, 0.0)
        assertEquals("Bien", done.notes)
        assertTrue(entries.any { it.abandoned })

        val summary = history.stats.first().summary(com.fitcoach.ai.core.engine.StatsPeriod.WEEK, LocalDate.now(clock))
        assertEquals(1, summary.sessions)
        assertEquals(30, summary.activeMinutes)
        assertEquals(100, summary.adherencePercent)

        val records = history.records.first()
        assertTrue(records.any { it.exerciseId == ex.exerciseId && it.type == RecordType.MAX_WEIGHT && it.value == 20.0 })
        assertEquals(done.sessionId, history.entry(done.sessionId).first()!!.sessionId)
    }

    @Test
    fun abandon() = runTest {
        repo.start(todayScheduleId())
        repo.abandon()
        assertNull(repo.activeWorkout.first())
    }

    @Test
    fun pas_de_recommandation_pour_un_exercice_en_duree() = runTest {
        val plank = PrescribedExercise("plank", "Planche", SessionBlock.MAIN, 3, durationSec = 30, restSec = 30)
        assertNull(repo.recommendation(plank, 0))
    }
}
