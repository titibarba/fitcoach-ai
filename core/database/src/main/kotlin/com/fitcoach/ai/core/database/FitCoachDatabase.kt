package com.fitcoach.ai.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.fitcoach.ai.core.database.dao.ProfileDao
import com.fitcoach.ai.core.database.entity.FitnessGoalEntity
import com.fitcoach.ai.core.database.entity.UserProfileEntity

/**
 * Base locale. Chaque évolution du schéma incrémente [version] et ajoute une migration
 * dans [DatabaseMigrations] — jamais de `fallbackToDestructiveMigration` : aucune perte de données.
 */
@Database(
    entities = [UserProfileEntity::class, FitnessGoalEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class FitCoachDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    companion object {
        const val NAME = "fitcoach.db"
    }
}

object DatabaseMigrations {
    val ALL: Array<androidx.room.migration.Migration> = emptyArray()
}
