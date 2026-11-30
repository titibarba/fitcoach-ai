package com.fitcoach.ai.core.database

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fitcoach.ai.core.database.entity.ExerciseEntity
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.database.entity.PersonalRecordEntity
import com.fitcoach.ai.core.database.entity.RecoveryLogEntity
import com.fitcoach.ai.core.database.entity.WorkoutPlanEntity
import com.fitcoach.ai.core.database.entity.WorkoutScheduleEntity
import com.fitcoach.ai.core.database.entity.WorkoutSessionEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Relations, contraintes et cascades du schéma v2. */
@RunWith(RobolectricTestRunner::class)
class TrainingDaoTest {

    private lateinit var db: FitCoachDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FitCoachDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun exercise(id: String, custom: Boolean = false, version: Int = 1) = ExerciseEntity(
        id = id, nameFr = id, nameEn = id, description = "d.", category = "STRENGTH", pattern = "SQUAT",
        primaryMuscle = "QUADS", secondaryMuscles = "", difficulty = 1, equipment = "",
        instructionsJson = "[]", mistakesJson = "[]", easierVariantId = null, easierVariantLabel = null,
        harderVariantId = null, harderVariantLabel = null, measurement = "REPS", sets = 3, repsMin = 8,
        repsMax = 12, durationMinSec = null, durationMaxSec = null, restSec = 60, perSide = false,
        stressedAreas = "", isCustom = custom, catalogVersion = version,
    )

    private suspend fun session(): Long = db.trainingDao().insertSession(
        WorkoutSessionEntity(scheduleId = null, title = "Séance", startedAtEpochMs = 1, endedAtEpochMs = null,
            activeDurationSec = 0, perceivedEffort = null, notes = "", status = "IN_PROGRESS"),
    )

    private fun set(sessionId: Long, exerciseId: String, n: Int) = ExerciseSetEntity(
        sessionId = sessionId, exerciseId = exerciseId, exerciseOrder = 0, setNumber = n, reps = 10,
        weightKg = 20.0, durationSec = null, distanceM = null, rpe = 7, completed = true, completedAtEpochMs = 2,
    )

    @Test
    fun suppression_d_une_seance_supprime_ses_series() = runTest {
        db.exerciseDao().upsertAll(listOf(exercise("squat")))
        val s = session()
        db.trainingDao().insertSet(set(s, "squat", 1))
        db.trainingDao().insertSet(set(s, "squat", 2))
        assertEquals(2, db.trainingDao().setsForSession(s).size)
        db.trainingDao().deleteSession(s)
        assertTrue(db.trainingDao().setsForSession(s).isEmpty())
    }

    @Test(expected = SQLiteConstraintException::class)
    fun une_serie_doit_referencer_un_exercice_existant() = runTest {
        val s = session()
        db.trainingDao().insertSet(set(s, "inexistant", 1))
    }

    @Test(expected = SQLiteConstraintException::class)
    fun pas_deux_fois_la_meme_serie() = runTest {
        db.exerciseDao().upsertAll(listOf(exercise("squat")))
        val s = session()
        db.trainingDao().insertSet(set(s, "squat", 1))
        db.trainingDao().insertSet(set(s, "squat", 1))
    }

    @Test
    fun suppression_d_un_programme_garde_l_historique_des_seances() = runTest {
        val dao = db.trainingDao()
        val plan = dao.insertPlan(WorkoutPlanEntity(name = "P", startEpochDay = 0, durationWeeks = 4, isActive = true, parametersJson = "{}", createdAtEpochMs = 0))
        val sched = dao.insertSchedule(WorkoutScheduleEntity(planId = plan, epochDay = 1, title = "A", sessionType = "STRENGTH", plannedMinutes = 30, contentJson = "{}", status = "DONE"))
        val sessionId = dao.insertSession(WorkoutSessionEntity(scheduleId = sched, title = "A", startedAtEpochMs = 1, endedAtEpochMs = 2, activeDurationSec = 60, perceivedEffort = 6, notes = "", status = "COMPLETED"))
        dao.deletePlan(plan)
        assertTrue(dao.schedulesForPlan(plan).isEmpty())
        val kept = dao.getSession(sessionId)!!
        assertNull(kept.scheduleId)
    }

    @Test
    fun un_seul_record_par_exercice_et_type() = runTest {
        db.exerciseDao().upsertAll(listOf(exercise("squat")))
        val dao = db.trainingDao()
        dao.upsertRecord(PersonalRecordEntity(exerciseId = "squat", recordType = "MAX_WEIGHT", value = 60.0, achievedAtEpochMs = 1, sessionId = null))
        val count = db.query("SELECT COUNT(*) FROM personal_record", null).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(1, count)
    }

    @Test
    fun un_journal_de_recuperation_par_jour() = runTest {
        val dao = db.trainingDao()
        dao.upsertRecoveryLog(RecoveryLogEntity(epochDay = 10, sleepQuality = 3, fatigue = 2, soreness = 1, energy = 4, motivation = 4, restingHeartRate = null, sleepMinutes = null, notesCipherText = null, source = "MANUAL"))
        val count = db.query("SELECT COUNT(*) FROM recovery_log WHERE epoch_day = 10", null).use { it.moveToFirst(); it.getInt(0) }
        assertEquals(1, count)
    }

    @Test
    fun mise_a_jour_du_catalogue_preserve_personnels_et_exercices_utilises() = runTest {
        val dao = db.exerciseDao()
        dao.upsertAll(listOf(exercise("old_used"), exercise("old_unused"), exercise("mine", custom = true)))
        val s = session()
        db.trainingDao().insertSet(set(s, "old_used", 1))

        dao.replaceCatalog(listOf(exercise("new_one", version = 2)))

        val ids = db.query("SELECT id FROM exercise ORDER BY id", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertEquals(listOf("mine", "new_one", "old_used"), ids)
    }
}
