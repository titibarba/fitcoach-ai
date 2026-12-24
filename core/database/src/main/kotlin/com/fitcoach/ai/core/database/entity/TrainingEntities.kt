package com.fitcoach.ai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Programme d'entraînement généré par le moteur (un seul actif à la fois). */
@Serializable
@Entity(tableName = "workout_plan", indices = [Index("is_active")])
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "duration_weeks") val durationWeeks: Int,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    /** Paramètres du moteur ayant servi à générer le programme (JSON), pour la traçabilité. */
    @ColumnInfo(name = "parameters_json") val parametersJson: String,
    @ColumnInfo(name = "created_at") val createdAtEpochMs: Long,
)

/** Séance planifiée dans le calendrier. */
@Serializable
@Entity(
    tableName = "workout_schedule",
    foreignKeys = [
        ForeignKey(WorkoutPlanEntity::class, ["id"], ["plan_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("plan_id"), Index("epoch_day")],
)
data class WorkoutScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "plan_id") val planId: Long,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    val title: String,
    /** STRENGTH, CARDIO, MOBILITY, MIXED, REST. */
    @ColumnInfo(name = "session_type") val sessionType: String,
    @ColumnInfo(name = "planned_minutes") val plannedMinutes: Int,
    /** Contenu prévu de la séance (JSON produit par le moteur). */
    @ColumnInfo(name = "content_json") val contentJson: String,
    /** PLANNED, DONE, SKIPPED, MOVED. */
    val status: String,
    @ColumnInfo(name = "moved_from_epoch_day") val movedFromEpochDay: Long? = null,
)

/** Séance réalisée (ou en cours) : sert à l'historique et à la reprise après fermeture. */
@Serializable
@Entity(
    tableName = "workout_session",
    foreignKeys = [
        ForeignKey(WorkoutScheduleEntity::class, ["id"], ["schedule_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("schedule_id"), Index("started_at"), Index("status")],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "schedule_id") val scheduleId: Long?,
    val title: String,
    @ColumnInfo(name = "started_at") val startedAtEpochMs: Long,
    @ColumnInfo(name = "ended_at") val endedAtEpochMs: Long?,
    @ColumnInfo(name = "active_duration_sec") val activeDurationSec: Int,
    /** Effort perçu global (RPE 1 à 10). */
    @ColumnInfo(name = "perceived_effort") val perceivedEffort: Int?,
    val notes: String,
    /** IN_PROGRESS, COMPLETED, ABANDONED. */
    val status: String,
    /** Contenu figé de la séance (JSON), y compris les exercices remplacés en cours de route. */
    @ColumnInfo(name = "prescription_json", defaultValue = "") val prescriptionJson: String = "",
    /** Début de la période active en cours (null = en pause). */
    @ColumnInfo(name = "active_since") val activeSinceEpochMs: Long? = null,
    @ColumnInfo(name = "accumulated_active_sec", defaultValue = "0") val accumulatedActiveSec: Int = 0,
    @ColumnInfo(name = "rest_ends_at") val restEndsAtEpochMs: Long? = null,
    @ColumnInfo(name = "paused_rest_remaining_sec") val pausedRestRemainingSec: Int? = null,
)

/** Série réalisée d'un exercice au cours d'une séance. */
@Serializable
@Entity(
    tableName = "exercise_set",
    foreignKeys = [
        ForeignKey(WorkoutSessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("session_id"), Index("exercise_id"), Index(value = ["session_id", "exercise_order", "set_number"], unique = true)],
)
data class ExerciseSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "exercise_order") val exerciseOrder: Int,
    @ColumnInfo(name = "set_number") val setNumber: Int,
    val reps: Int?,
    @ColumnInfo(name = "weight_kg") val weightKg: Double?,
    @ColumnInfo(name = "duration_sec") val durationSec: Int?,
    @ColumnInfo(name = "distance_m") val distanceM: Double?,
    /** Effort perçu de la série (RPE 1 à 10). */
    val rpe: Int?,
    val completed: Boolean,
    val skipped: Boolean = false,
    @ColumnInfo(name = "completed_at") val completedAtEpochMs: Long?,
    /** Douleur signalée sur cette série : bloque toute progression et exclut la série des records. */
    @ColumnInfo(name = "pain_reported", defaultValue = "0") val painReported: Boolean = false,
    @ColumnInfo(name = "technique_doubt", defaultValue = "0") val techniqueDoubt: Boolean = false,
)

/** Record personnel par exercice et par type de mesure. */
@Serializable
@Entity(
    tableName = "personal_record",
    foreignKeys = [
        ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(WorkoutSessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("exercise_id"), Index("session_id"), Index(value = ["exercise_id", "record_type"], unique = true)],
)
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    /** MAX_WEIGHT, MAX_REPS, ESTIMATED_1RM, LONGEST_DURATION, LONGEST_DISTANCE. */
    @ColumnInfo(name = "record_type") val recordType: String,
    val value: Double,
    @ColumnInfo(name = "achieved_at") val achievedAtEpochMs: Long,
    @ColumnInfo(name = "session_id") val sessionId: Long?,
)

/** Journal quotidien de récupération (indicateurs subjectifs, jamais un diagnostic). */
@Serializable
@Entity(tableName = "recovery_log", indices = [Index(value = ["epoch_day"], unique = true)])
data class RecoveryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    /** Échelles de 1 (faible) à 5 (élevé). */
    @ColumnInfo(name = "sleep_quality") val sleepQuality: Int?,
    val fatigue: Int?,
    val soreness: Int?,
    val energy: Int?,
    val motivation: Int?,
    @ColumnInfo(name = "resting_hr") val restingHeartRate: Int?,
    @ColumnInfo(name = "sleep_minutes") val sleepMinutes: Int?,
    /** Remarques libres (peuvent contenir des informations de santé) : chiffrées. */
    @ColumnInfo(name = "notes_cipher") val notesCipherText: String?,
    /** MANUAL, HEALTH_CONNECT ou MANUAL+HEALTH_CONNECT. */
    val source: String,
    /** Symptômes d'alerte signalés (données de santé) : chiffrés. Ajouté en v4. */
    @ColumnInfo(name = "symptoms_cipher") val symptomsCipherText: String? = null,
)

@Serializable
@Entity(tableName = "body_measurement", indices = [Index("epoch_day")])
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "weight_kg") val weightKg: Double?,
    @ColumnInfo(name = "body_fat_pct") val bodyFatPercent: Double?,
    @ColumnInfo(name = "waist_cm") val waistCm: Double?,
    val source: String,
)

/** Hydratation quotidienne (module nutrition, phase 9). */
@Serializable
@Entity(tableName = "hydration_log", indices = [Index(value = ["epoch_day"], unique = true)])
data class HydrationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "water_ml") val waterMl: Int,
)

/** Préférences d'entraînement et consentements (une seule ligne). */
@Serializable
@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Long = UserProfileEntity.SINGLE_USER_ID,
    @ColumnInfo(name = "week_starts_on") val weekStartsOn: String = "MONDAY",
    @ColumnInfo(name = "reminders_enabled") val remindersEnabled: Boolean = false,
    @ColumnInfo(name = "reminder_minute_of_day") val reminderMinuteOfDay: Int = 18 * 60,
    @ColumnInfo(name = "ai_assistant_consent") val aiAssistantConsent: Boolean = false,
    @ColumnInfo(name = "health_connect_consent") val healthConnectConsent: Boolean = false,
    @ColumnInfo(name = "consent_updated_at") val consentUpdatedAtEpochMs: Long? = null,
)
