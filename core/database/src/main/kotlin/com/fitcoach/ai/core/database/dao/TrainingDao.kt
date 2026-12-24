package com.fitcoach.ai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.fitcoach.ai.core.database.entity.BodyMeasurementEntity
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.database.entity.PersonalRecordEntity
import com.fitcoach.ai.core.database.entity.RecoveryLogEntity
import com.fitcoach.ai.core.database.entity.UserPreferencesEntity
import com.fitcoach.ai.core.database.entity.WorkoutPlanEntity
import com.fitcoach.ai.core.database.entity.WorkoutScheduleEntity
import com.fitcoach.ai.core.database.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

/** Accès de base aux données d'entraînement ; enrichi au fil des phases 4 à 8. */
@Dao
interface TrainingDao {
    @Insert suspend fun insertPlan(plan: WorkoutPlanEntity): Long
    @Insert suspend fun insertSchedule(schedule: WorkoutScheduleEntity): Long
    @Insert suspend fun insertSession(session: WorkoutSessionEntity): Long
    @Insert suspend fun insertSet(set: ExerciseSetEntity): Long
    @Upsert suspend fun upsertRecord(record: PersonalRecordEntity)
    @Upsert suspend fun upsertRecoveryLog(log: RecoveryLogEntity)

    @Query("SELECT * FROM recovery_log WHERE epoch_day = :epochDay")
    suspend fun recoveryLog(epochDay: Long): RecoveryLogEntity?

    @Query("SELECT * FROM recovery_log WHERE epoch_day BETWEEN :fromDay AND :toDay ORDER BY epoch_day")
    fun observeRecoveryLogs(fromDay: Long, toDay: Long): kotlinx.coroutines.flow.Flow<List<RecoveryLogEntity>>

    @Query("SELECT * FROM recovery_log WHERE epoch_day BETWEEN :fromDay AND :toDay ORDER BY epoch_day")
    suspend fun recoveryLogs(fromDay: Long, toDay: Long): List<RecoveryLogEntity>

    @Query("DELETE FROM recovery_log WHERE id = :id")
    suspend fun deleteRecoveryLog(id: Long)
    @Insert suspend fun insertMeasurement(measurement: BodyMeasurementEntity): Long

    @Query("SELECT * FROM body_measurement WHERE epoch_day >= :fromDay AND weight_kg IS NOT NULL ORDER BY epoch_day, id")
    fun observeWeights(fromDay: Long): kotlinx.coroutines.flow.Flow<List<BodyMeasurementEntity>>

    @Query("DELETE FROM body_measurement WHERE epoch_day = :epochDay AND source = :source")
    suspend fun deleteMeasurementsOn(epochDay: Long, source: String)

    @Query("DELETE FROM body_measurement") suspend fun deleteAllMeasurements()

    @Upsert suspend fun upsertHydration(log: com.fitcoach.ai.core.database.entity.HydrationLogEntity)

    @Query("SELECT * FROM hydration_log WHERE epoch_day = :epochDay")
    suspend fun hydration(epochDay: Long): com.fitcoach.ai.core.database.entity.HydrationLogEntity?

    @Query("SELECT * FROM hydration_log WHERE epoch_day >= :fromDay ORDER BY epoch_day")
    fun observeHydration(fromDay: Long): kotlinx.coroutines.flow.Flow<List<com.fitcoach.ai.core.database.entity.HydrationLogEntity>>

    @Query("DELETE FROM hydration_log") suspend fun deleteAllHydration()

    @Query("SELECT * FROM exercise_set WHERE session_id = :sessionId ORDER BY exercise_order, set_number")
    suspend fun setsForSession(sessionId: Long): List<ExerciseSetEntity>

    @Query("DELETE FROM workout_session WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM workout_plan WHERE id = :planId")
    suspend fun deletePlan(planId: Long)

    @Query("SELECT * FROM workout_schedule WHERE plan_id = :planId")
    suspend fun schedulesForPlan(planId: Long): List<WorkoutScheduleEntity>

    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun getSession(id: Long): WorkoutSessionEntity?

    // --- Séance en cours ---

    @Query("SELECT * FROM workout_session WHERE status = 'IN_PROGRESS' ORDER BY started_at DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_session WHERE status = 'IN_PROGRESS' ORDER BY started_at DESC LIMIT 1")
    suspend fun getActiveSession(): WorkoutSessionEntity?

    @Update suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("SELECT * FROM exercise_set WHERE session_id = :sessionId ORDER BY exercise_order, set_number")
    fun observeSets(sessionId: Long): Flow<List<ExerciseSetEntity>>

    /** Séances terminées contenant cet exercice (hors séance [exceptSessionId]), de la plus récente à la plus ancienne. */
    @Query(
        """SELECT DISTINCT w.id FROM workout_session w JOIN exercise_set s ON s.session_id = w.id
           WHERE s.exercise_id = :exerciseId AND w.status = 'COMPLETED' AND (s.skipped = 0 OR s.pain_reported = 1) AND w.id != :exceptSessionId
           ORDER BY w.started_at DESC, w.id DESC LIMIT :limit""",
    )
    suspend fun recentSessionsWithExercise(exerciseId: String, exceptSessionId: Long, limit: Int): List<Long>

    /** Séries d'un exercice dans une séance, y compris celles passées (pour conserver un signalement de douleur). */
    @Query("SELECT * FROM exercise_set WHERE session_id = :sessionId AND exercise_id = :exerciseId ORDER BY set_number")
    suspend fun setsOf(sessionId: Long, exerciseId: String): List<ExerciseSetEntity>

    @Query("SELECT * FROM personal_record WHERE exercise_id = :exerciseId AND record_type = :type")
    suspend fun getRecord(exerciseId: String, type: String): PersonalRecordEntity?

    // --- Historique et statistiques ---

    @Query("SELECT * FROM workout_session WHERE status IN ('COMPLETED', 'ABANDONED') ORDER BY started_at DESC")
    fun observeFinishedSessions(): Flow<List<WorkoutSessionEntity>>

    @Query(
        """SELECT s.* FROM exercise_set s JOIN workout_session w ON w.id = s.session_id
           WHERE w.status = 'COMPLETED' ORDER BY s.session_id, s.exercise_order, s.set_number""",
    )
    fun observeCompletedSets(): Flow<List<ExerciseSetEntity>>

    @Query("SELECT * FROM workout_session WHERE id = :id")
    fun observeSession(id: Long): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_schedule")
    fun observeAllSchedules(): Flow<List<WorkoutScheduleEntity>>

    @Query("SELECT * FROM personal_record ORDER BY achieved_at DESC")
    fun observeRecords(): Flow<List<PersonalRecordEntity>>

    // --- Programme et calendrier ---

    @Query("SELECT * FROM workout_plan WHERE is_active = 1 ORDER BY id DESC LIMIT 1")
    fun observeActivePlan(): Flow<WorkoutPlanEntity?>

    @Query("SELECT * FROM workout_plan WHERE is_active = 1 ORDER BY id DESC LIMIT 1")
    suspend fun getActivePlan(): WorkoutPlanEntity?

    @Query("UPDATE workout_plan SET is_active = 0 WHERE is_active = 1")
    suspend fun deactivatePlans()

    @Query("DELETE FROM workout_schedule WHERE plan_id = :planId AND status = 'PLANNED' AND epoch_day >= :fromEpochDay")
    suspend fun deletePlannedFrom(planId: Long, fromEpochDay: Long)

    @Insert suspend fun insertSchedules(schedules: List<WorkoutScheduleEntity>)

    @Query("SELECT * FROM workout_schedule WHERE plan_id = :planId ORDER BY epoch_day")
    fun observeSchedules(planId: Long): Flow<List<WorkoutScheduleEntity>>

    @Query("SELECT * FROM workout_schedule WHERE id = :id")
    fun observeSchedule(id: Long): Flow<WorkoutScheduleEntity?>

    @Query("SELECT * FROM workout_schedule WHERE id = :id")
    suspend fun getSchedule(id: Long): WorkoutScheduleEntity?

    @Query("SELECT COUNT(*) FROM workout_schedule WHERE plan_id = :planId AND epoch_day = :epochDay AND id != :exceptId AND status != 'SKIPPED'")
    suspend fun countOnDay(planId: Long, epochDay: Long, exceptId: Long): Int

    @Update suspend fun updateSchedule(schedule: WorkoutScheduleEntity)

    @Transaction
    suspend fun replaceActivePlan(plan: WorkoutPlanEntity, schedules: (Long) -> List<WorkoutScheduleEntity>, todayEpochDay: Long): Long {
        getActivePlan()?.let { old -> deletePlannedFrom(old.id, todayEpochDay) }
        deactivatePlans()
        val id = insertPlan(plan)
        insertSchedules(schedules(id))
        return id
    }
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1")
    fun observe(): Flow<UserPreferencesEntity?>

    @Upsert
    suspend fun upsert(preferences: UserPreferencesEntity)
}

/** Lecture complète de toutes les tables, pour l'exportation des données personnelles. */
@Dao
interface ExportDao {
    @Query("SELECT * FROM user_preferences") suspend fun preferences(): List<UserPreferencesEntity>
    @Query("SELECT * FROM exercise WHERE is_custom = 1") suspend fun customExercises(): List<com.fitcoach.ai.core.database.entity.ExerciseEntity>
    @Query("SELECT * FROM workout_plan") suspend fun plans(): List<WorkoutPlanEntity>
    @Query("SELECT * FROM workout_schedule") suspend fun schedules(): List<WorkoutScheduleEntity>
    @Query("SELECT * FROM workout_session") suspend fun sessions(): List<WorkoutSessionEntity>
    @Query("SELECT * FROM exercise_set") suspend fun sets(): List<ExerciseSetEntity>
    @Query("SELECT * FROM personal_record") suspend fun records(): List<PersonalRecordEntity>
    @Query("SELECT * FROM recovery_log") suspend fun recoveryLogs(): List<RecoveryLogEntity>
    @Query("SELECT * FROM body_measurement") suspend fun measurements(): List<BodyMeasurementEntity>
    @Query("SELECT * FROM hydration_log") suspend fun hydrationLogs(): List<com.fitcoach.ai.core.database.entity.HydrationLogEntity>
}
