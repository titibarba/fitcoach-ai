package com.fitcoach.ai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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
    @Insert suspend fun insertMeasurement(measurement: BodyMeasurementEntity): Long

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
}
