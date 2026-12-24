package com.fitcoach.ai.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.fitcoach.ai.core.database.dao.ExerciseDao
import com.fitcoach.ai.core.database.dao.ExportDao
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.database.dao.TrainingDao
import com.fitcoach.ai.core.database.dao.UserPreferencesDao
import com.fitcoach.ai.core.database.entity.BodyMeasurementEntity
import com.fitcoach.ai.core.database.entity.ExerciseEntity
import com.fitcoach.ai.core.database.entity.ExerciseSetEntity
import com.fitcoach.ai.core.database.entity.FitnessGoalEntity
import com.fitcoach.ai.core.database.entity.PersonalRecordEntity
import com.fitcoach.ai.core.database.entity.RecoveryLogEntity
import com.fitcoach.ai.core.database.entity.UserPreferencesEntity
import com.fitcoach.ai.core.database.entity.UserProfileEntity
import com.fitcoach.ai.core.database.entity.WorkoutPlanEntity
import com.fitcoach.ai.core.database.entity.WorkoutScheduleEntity
import com.fitcoach.ai.core.database.entity.WorkoutSessionEntity

/**
 * Base locale. Chaque évolution du schéma incrémente [version] et ajoute une migration
 * (automatique quand c'est possible, sinon dans [DatabaseMigrations]) —
 * jamais de `fallbackToDestructiveMigration` : aucune perte de données.
 *
 * Historique : v1 = profil et objectifs (phase 2) ; v2 = exercices, programmes, séances,
 * séries, records, récupération, mensurations, préférences et consentements (phase 3) ;
 * v3 = état de la séance en cours (reprise après fermeture) et signalements par série (phase 5) ;
 * v4 = symptômes d'alerte chiffrés dans le journal de récupération (phase 8) ;
 * v5 = journal d'hydratation (phase 9).
 */
@Database(
    entities = [
        UserProfileEntity::class, FitnessGoalEntity::class,
        ExerciseEntity::class, WorkoutPlanEntity::class, WorkoutScheduleEntity::class,
        WorkoutSessionEntity::class, ExerciseSetEntity::class, PersonalRecordEntity::class,
        RecoveryLogEntity::class, BodyMeasurementEntity::class, UserPreferencesEntity::class,
        com.fitcoach.ai.core.database.entity.HydrationLogEntity::class,
    ],
    version = 5,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5)],
)
abstract class FitCoachDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun trainingDao(): TrainingDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun exportDao(): ExportDao

    companion object {
        const val NAME = "fitcoach.db"
    }
}

/** Migrations manuelles (celles que Room ne peut pas générer automatiquement). */
object DatabaseMigrations {
    val ALL: Array<Migration> = emptyArray()
}
